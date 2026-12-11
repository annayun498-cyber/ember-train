package com.embertrain.service.cache;

import java.util.Optional;

public interface IdempotencyStore {
    Optional<String> getResponse(String key);
    boolean tryAcquire(String key);
    void saveResponse(String key, String playerId, String responseJson);
    void releaseOnFailure(String key);
}
