package com.embertrain.service.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "ember.redis.enabled", havingValue = "true")
public class RedisActiveRunCache implements ActiveRunCache {
    private static final String PREFIX = "ember:run:";
    private static final Duration TTL = Duration.ofMinutes(30);

    private final StringRedisTemplate redis;

    public RedisActiveRunCache(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public Optional<String> get(String runId) {
        return Optional.ofNullable(redis.opsForValue().get(PREFIX + runId));
    }

    @Override
    public void put(String runId, String stateJson) {
        redis.opsForValue().set(PREFIX + runId, stateJson, TTL);
    }

    @Override
    public void evict(String runId) {
        redis.delete(PREFIX + runId);
    }
}
