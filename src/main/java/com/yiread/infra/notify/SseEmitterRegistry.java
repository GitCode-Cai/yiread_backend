package com.yiread.infra.notify;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 线程安全的 SSE 连接注册表，管理 userId → SseEmitter 映射。
 * 每个用户只保留最新一条连接，新连接注册时旧连接会被主动 complete。
 * 内置心跳机制：每 25 秒向所有活跃连接发送 SSE 注释行，防止 Nginx 因 proxy_read_timeout 断开连接。
 */
@Component
public class SseEmitterRegistry {

    private static final int HEARTBEAT_INTERVAL_SECONDS = 25;

    private final Map<String, SseEmitter> registry = new ConcurrentHashMap<>();

    private final ScheduledExecutorService heartbeatScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "sse-heartbeat");
                t.setDaemon(true);
                return t;
            });

    @PostConstruct
    public void startHeartbeat() {
        heartbeatScheduler.scheduleAtFixedRate(
                this::sendHeartbeatToAll,
                HEARTBEAT_INTERVAL_SECONDS,
                HEARTBEAT_INTERVAL_SECONDS,
                TimeUnit.SECONDS
        );
    }

    @PreDestroy
    public void stopHeartbeat() {
        heartbeatScheduler.shutdown();
        try {
            if (!heartbeatScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                heartbeatScheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            heartbeatScheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private void sendHeartbeatToAll() {
        for (Map.Entry<String, SseEmitter> entry : registry.entrySet()) {
            try {
                entry.getValue().send(SseEmitter.event().comment("heartbeat"));
            } catch (Exception e) {
                registry.remove(entry.getKey(), entry.getValue());
            }
        }
    }

    /**
     * 注册并返回一个新 SseEmitter。若该用户已有连接，旧连接会被主动 complete。
     * 连接断开时自动从注册表移除。
     */
    public SseEmitter register(String userId) {
        // 0L 表示不超时，由客户端或服务器网络层控制生命周期
        SseEmitter emitter = new SseEmitter(0L);
        SseEmitter old = registry.put(userId, emitter);
        if (old != null) {
            try {
                old.complete();
            } catch (Exception ignored) {}
        }
        Runnable cleanup = () -> registry.remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        return emitter;
    }

    /**
     * 向指定用户的活跃连接推送 SSE 事件。
     */
    public void send(String userId, String eventName, Object data) {
        SseEmitter emitter = registry.get(userId);
        if (emitter == null) return;
        try {
            emitter.send(SseEmitter.event().name(eventName).data(data));
        } catch (Exception e) {
            registry.remove(userId, emitter);
        }
    }
}
