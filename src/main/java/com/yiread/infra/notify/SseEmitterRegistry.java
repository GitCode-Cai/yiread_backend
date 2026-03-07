package com.yiread.infra.notify;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 线程安全的 SSE 连接注册表，管理 userId → List<SseEmitter> 映射。
 * 支持同一用户同时持有多个标签页连接。
 */
@Component
public class SseEmitterRegistry {

    private final Map<String, CopyOnWriteArrayList<SseEmitter>> registry = new ConcurrentHashMap<>();

    /**
     * 注册并返回一个新 SseEmitter，连接断开时自动从注册表移除。
     */
    public SseEmitter register(String userId) {
        // 0L 表示不超时，由客户端或服务器网络层控制生命周期
        SseEmitter emitter = new SseEmitter(0L);
        registry.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(emitter);
        Runnable cleanup = () -> remove(userId, emitter);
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
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (Exception e) {
                remove(userId, emitter);
            }
        }
    }

    public boolean isConnected(String userId) {
        List<SseEmitter> list = registry.get(userId);
        return list != null && !list.isEmpty();
    }

    private void remove(String userId, SseEmitter emitter) {
        registry.computeIfPresent(userId, (k, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
    }
}
