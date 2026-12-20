package com.medipulse.store;

import com.medipulse.dto.ReportDtos.ReportResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Cache-aside store for lab reports. Uses Redis when medipulse.redis.enabled=true,
 * and falls back to an in-memory TTL map for standalone local execution.
 */
@Component
public class CacheStore {

    private static final String KEY_PREFIX = "medipulse:report:";

    private final boolean redisEnabled;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Map<String, CacheEntry> localCache = new ConcurrentHashMap<>();

    public CacheStore(@Value("${medipulse.redis.enabled:false}") boolean redisEnabled,
                      @Autowired(required = false) StringRedisTemplate redisTemplate,
                      ObjectMapper objectMapper) {
        this.redisEnabled = redisEnabled && redisTemplate != null;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public Optional<ReportResponse> getReport(Long id) {
        String key = KEY_PREFIX + id;
        if (redisEnabled) {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(json, ReportResponse.class));
        }
        CacheEntry entry = localCache.get(key);
        if (entry == null || Instant.now().isAfter(entry.expiresAt())) {
            localCache.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.value());
    }

    public void putReport(Long id, ReportResponse report, Duration ttl) {
        String key = KEY_PREFIX + id;
        if (redisEnabled) {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(report), ttl);
            return;
        }
        localCache.put(key, new CacheEntry(report, Instant.now().plus(ttl)));
    }

    public void evictReport(Long id) {
        String key = KEY_PREFIX + id;
        if (redisEnabled) {
            redisTemplate.delete(key);
            return;
        }
        localCache.remove(key);
    }

    private record CacheEntry(ReportResponse value, Instant expiresAt) {}
}
