package com.medipulse.store;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Sliding-window rate limiter backed by Redis ZSET when enabled, or in-memory deque locally.
 */
@Component
public class RateLimiterStore {

    private static final String KEY_PREFIX = "medipulse:rl:";

    private final boolean redisEnabled;
    private final StringRedisTemplate redisTemplate;
    private final Map<String, Deque<Long>> localWindows = new ConcurrentHashMap<>();

    public RateLimiterStore(@Value("${medipulse.redis.enabled:false}") boolean redisEnabled,
                            @Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.redisEnabled = redisEnabled && redisTemplate != null;
        this.redisTemplate = redisTemplate;
    }

    public boolean allowRequest(String subjectKey, int maxRequests, Duration window) {
        long nowMs = Instant.now().toEpochMilli();
        long windowStartMs = nowMs - window.toMillis();

        if (redisEnabled) {
            String key = KEY_PREFIX + subjectKey;
            redisTemplate.opsForZSet().removeRangeByScore(key, 0, windowStartMs);
            Long count = redisTemplate.opsForZSet().zCard(key);
            if (count != null && count >= maxRequests) {
                return false;
            }
            redisTemplate.opsForZSet().add(key, nowMs + "-" + UUID.randomUUID(), nowMs);
            redisTemplate.expire(key, window);
            return true;
        }

        Deque<Long> timestamps = localWindows.computeIfAbsent(subjectKey, k -> new ConcurrentLinkedDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= windowStartMs) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(nowMs);
            return true;
        }
    }
}
