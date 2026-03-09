package com.yiread.infra.notify;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 线程安全的 SSE 连接注册表，管理 userId → List&lt;SseEmitter&gt; 映射。
 * 每个用户可同时维持多条 SSE 连接（如多个标签页/设备）。
 * 内置心跳机制：每 25 秒向所有活跃连接发送 SSE 注释行，防止 Nginx 因 proxy_read_timeout 断开连接。
 */
@Component
public class SseEmitterRegistry {

    private static final int HEARTBEAT_INTERVAL_SECONDS = 25;

    private final Map<String, List<SseEmitter>> registry = new ConcurrentHashMap<>();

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
        for (Map.Entry<String, List<SseEmitter>> entry : registry.entrySet()) {
            List<SseEmitter> emitters = entry.getValue();
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().comment("heartbeat"));
                } catch (Exception e) {
                    emitters.remove(emitter);
                }
            }
            if (emitters.isEmpty()) {
                registry.remove(entry.getKey(), emitters);
            }
        }
    }

    /**
     * 注册并返回一个新 SseEmitter。同一用户可同时拥有多条连接。
     * 连接断开时自动从注册表移除。
     */
    public SseEmitter register(String userId) {
        // 0L 表示不超时，由客户端或服务器网络层控制生命周期
        SseEmitter emitter = new SseEmitter(0L);
        List<SseEmitter> emitters = registry.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>());
        emitters.add(emitter);
        Runnable cleanup = () -> {
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                registry.remove(userId, emitters);
            }
        };
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        return emitter;
    }

    /**
     * 向指定用户的所有活跃连接推送 SSE 事件。
     */
    public void send(String userId, String eventName, Object data) {
        List<SseEmitter> emitters = registry.get(userId);
        if (emitters == null || emitters.isEmpty()) return;
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (Exception e) {
                emitters.remove(emitter);
            }
        }
    }
}
