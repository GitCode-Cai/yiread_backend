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


@Slf4j
@Component
public class UserPresenceCache {

    private static final String KEY_PREFIX = "user:presence:";
    private static final String LAST_SEEN_PREFIX = "user:last_seen:";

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

    
    public void set(String userId, PresenceData data) {
        try {
            String json = this.objectMapper.writeValueAsString(data);
            this.redis.opsForValue().set(KEY_PREFIX + userId, json, this.onlineWindowSeconds, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("Failed to serialize presence data for user {}: {}", userId, e.getMessage());
        }
    }

    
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

    
    private static final long LAST_SEEN_TTL_SECONDS = 90L * 24 * 3600;

    
    public void setLastSeenAt(String userId, long epochSeconds) {
        this.redis.opsForValue().set(
                LAST_SEEN_PREFIX + userId,
                String.valueOf(epochSeconds),
                LAST_SEEN_TTL_SECONDS,
                TimeUnit.SECONDS
        );
    }

    
    public Map<String, Long> getLastSeenAtBatch(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        List<String> keys = new ArrayList<>(userIds.size());
        for (String uid : userIds) {
            keys.add(LAST_SEEN_PREFIX + uid);
        }
        List<String> values = this.redis.opsForValue().multiGet(keys);
        Map<String, Long> result = new HashMap<>(userIds.size());
        for (int i = 0; i < userIds.size(); i++) {
            String val = (values != null) ? values.get(i) : null;
            if (val != null && !val.isBlank()) {
                try {
                    result.put(userIds.get(i), Long.parseLong(val));
                } catch (NumberFormatException e) {
                    log.warn("Invalid last_seen value for user {}: {}", userIds.get(i), val);
                }
            }
        }
        return result;
    }
}
