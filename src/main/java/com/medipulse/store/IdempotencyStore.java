package com.medipulse.store;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Idempotency store preventing duplicate ingestion of the same event/key.
 */
@Component
public class IdempotencyStore {

    private static final String KEY_PREFIX = "medipulse:idemp:";

    private final boolean redisEnabled;
    private final StringRedisTemplate redisTemplate;
    private final Map<String, IdempEntry> localEntries = new ConcurrentHashMap<>();

    public IdempotencyStore(@Value("${medipulse.redis.enabled:false}") boolean redisEnabled,
                            @Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.redisEnabled = redisEnabled && redisTemplate != null;
        this.redisTemplate = redisTemplate;
    }

    /**
     * Atomically records a trackingId for an idempotencyKey if absent.
     * @return empty if newly claimed, or existing trackingId if duplicate.
     */
    public Optional<String> claimOrGetExisting(String idempotencyKey, String trackingId, Duration ttl) {
        String key = KEY_PREFIX + idempotencyKey;
        if (redisEnabled) {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, trackingId, ttl);
            if (Boolean.TRUE.equals(acquired)) {
                return Optional.empty();
            }
            return Optional.ofNullable(redisTemplate.opsForValue().get(key));
        }

        Instant now = Instant.now();
        localEntries.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt()));
        IdempEntry existing = localEntries.putIfAbsent(key, new IdempEntry(trackingId, now.plus(ttl)));
        return existing == null ? Optional.empty() : Optional.of(existing.trackingId());
    }

    private record IdempEntry(String trackingId, Instant expiresAt) {}
}
