package com.embertrain.service.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Redis-backed atomic idempotency store using SET NX EX to prevent concurrent duplicate execution.
 */
@Component
@ConditionalOnProperty(name = "ember.redis.enabled", havingValue = "true")
public class RedisIdempotencyStore implements IdempotencyStore {
    private static final String PREFIX = "ember:idem:";
    private static final String LOCK_SENTINEL = "__PROCESSING__";
    private static final Duration LOCK_TTL = Duration.ofSeconds(30);
    private static final Duration RESULT_TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate redis;

    public RedisIdempotencyStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public Optional<String> getResponse(String key) {
        String val = redis.opsForValue().get(PREFIX + key);
        if (val == null || LOCK_SENTINEL.equals(val)) {
            return Optional.empty();
        }
        return Optional.of(val);
    }

    @Override
    public boolean tryAcquire(String key) {
        Boolean acquired = redis.opsForValue().setIfAbsent(PREFIX + key, LOCK_SENTINEL, LOCK_TTL);
        return Boolean.TRUE.equals(acquired);
    }

    @Override
    public void saveResponse(String key, String playerId, String responseJson) {
        redis.opsForValue().set(PREFIX + key, responseJson, RESULT_TTL);
    }

    @Override
    public void releaseOnFailure(String key) {
        redis.delete(PREFIX + key);
    }
}
