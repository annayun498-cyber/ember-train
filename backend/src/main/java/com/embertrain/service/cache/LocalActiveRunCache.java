package com.embertrain.service.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "ember.redis.enabled", havingValue = "false", matchIfMissing = true)
public class LocalActiveRunCache implements ActiveRunCache {
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    @Override
    public Optional<String> get(String runId) {
        return Optional.ofNullable(cache.get(runId));
    }

    @Override
    public void put(String runId, String stateJson) {
        cache.put(runId, stateJson);
    }

    @Override
    public void evict(String runId) {
        cache.remove(runId);
    }
}
