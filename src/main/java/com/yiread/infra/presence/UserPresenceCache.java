package com.yiread.infra.presence;

import com.alibaba.fastjson.JSON;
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
@Component
public class UserPresenceCache {

    private static final String KEY_PREFIX = "user:presence:";

    private final StringRedisTemplate redis;
    private final long onlineWindowSeconds;

    public UserPresenceCache(
            StringRedisTemplate redis,
            @Value("${user.presence.online-window-seconds:120}") long onlineWindowSeconds
    ) {
        this.redis = redis;
        this.onlineWindowSeconds = onlineWindowSeconds;
    }

    public record PresenceData(long clientTs, String sessionId, long seq) {}

    /** 读取上一次心跳数据，null 表示首次/已过期 */
    public PresenceData get(String userId) {
        String json = this.redis.opsForValue().get(KEY_PREFIX + userId);
        if (json == null || json.isBlank()) {
            return null;
        }
        return JSON.parseObject(json, PresenceData.class);
    }

    /** 写入新心跳数据并刷新 TTL */
    public void set(String userId, PresenceData data) {
        this.redis.opsForValue().set(
                KEY_PREFIX + userId,
                JSON.toJSONString(data),
                this.onlineWindowSeconds,
                TimeUnit.SECONDS
        );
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
