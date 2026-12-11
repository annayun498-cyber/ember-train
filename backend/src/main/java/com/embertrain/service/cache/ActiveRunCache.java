package com.embertrain.service.cache;

import java.util.Optional;

/**
 * Cache-Aside abstraction for active run state JSON (Redis in docker profile, ConcurrentHashMap locally).
 */
public interface ActiveRunCache {
    Optional<String> get(String runId);
    void put(String runId, String stateJson);
    void evict(String runId);
}
