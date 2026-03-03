package com.yiread.infra.presence;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 用户在线心跳 Redis 缓存。
 * Key: user:presence:{userId}，TTL 由 user.presence.online-window-seconds 决定。
 * Key 存在 = 在线；Key 过期/不存在 = 离线。
 */
@Slf4j
@Component
public class UserPresenceCache {

    private static final String KEY_PREFIX = "user:presence:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final long onlineWindowSeconds;

    public UserPresenceCache(
            StringRedisTemplate redis,
            ObjectMapper objectMapper,
            @Value("${user.presence.online-window-seconds:120}") long onlineWindowSeconds
    ) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.onlineWindowSeconds = onlineWindowSeconds;
    }

    public record PresenceData(long clientTs, String sessionId, long seq) {}

    /** 读取上一次心跳数据，null 表示首次/已过期 */
    public PresenceData get(String userId) {
        String json = this.redis.opsForValue().get(KEY_PREFIX + userId);
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return this.objectMapper.readValue(json, PresenceData.class);
        } catch (Exception e) {
            log.warn("Failed to deserialize presence data for user {}: {}", userId, e.getMessage());
            return null;
        }
    }

    /** 写入新心跳数据并刷新 TTL */
    public void set(String userId, PresenceData data) {
        try {
            String json = this.objectMapper.writeValueAsString(data);
            this.redis.opsForValue().set(KEY_PREFIX + userId, json, this.onlineWindowSeconds, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("Failed to serialize presence data for user {}: {}", userId, e.getMessage());
        }
    }

    /** 批量判断在线状态（pipeline 减少 RTT） */
    public Map<String, Boolean> getOnlineStatus(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }

        List<String> keys = new ArrayList<>(userIds.size());
        for (String uid : userIds) {
            keys.add(KEY_PREFIX + uid);
        }

        List<String> values = this.redis.opsForValue().multiGet(keys);
        Map<String, Boolean> result = new HashMap<>(userIds.size());
        for (int i = 0; i < userIds.size(); i++) {
            String val = (values != null) ? values.get(i) : null;
            result.put(userIds.get(i), val != null && !val.isBlank());
        }
        return result;
    }
}
