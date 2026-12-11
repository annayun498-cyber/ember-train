package com.embertrain.service.cache;

import com.embertrain.entity.IdempotencyRecord;
import com.embertrain.repository.IdempotencyRecordRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "ember.redis.enabled", havingValue = "false", matchIfMissing = true)
public class JpaIdempotencyStore implements IdempotencyStore {
    private final IdempotencyRecordRepository repo;
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();

    public JpaIdempotencyStore(IdempotencyRecordRepository repo) {
        this.repo = repo;
    }

    @Override
    public Optional<String> getResponse(String key) {
        return repo.findById(key).map(IdempotencyRecord::getResponseJson);
    }

    @Override
    public boolean tryAcquire(String key) {
        return inFlight.add(key);
    }

    @Override
    public void saveResponse(String key, String playerId, String responseJson) {
        IdempotencyRecord rec = new IdempotencyRecord();
        rec.setIdempotencyKey(key);
        rec.setPlayerId(playerId);
        rec.setResponseJson(responseJson);
        repo.save(rec);
        inFlight.remove(key);
    }

    @Override
    public void releaseOnFailure(String key) {
        inFlight.remove(key);
    }
}
