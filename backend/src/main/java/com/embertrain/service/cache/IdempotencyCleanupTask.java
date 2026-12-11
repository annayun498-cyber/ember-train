package com.embertrain.service.cache;

import com.embertrain.repository.IdempotencyRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * Periodically purges expired idempotency records from the relational table so it does not grow unbounded.
 */
@Component
public class IdempotencyCleanupTask {
    private static final Logger log = LoggerFactory.getLogger(IdempotencyCleanupTask.class);
    private static final Duration RETENTION = Duration.ofHours(24);

    private final IdempotencyRecordRepository repo;

    public IdempotencyCleanupTask(IdempotencyRecordRepository repo) {
        this.repo = repo;
    }

    @Scheduled(fixedRateString = "${ember.idempotency.cleanup-ms:3600000}")
    @Transactional
    public void purgeExpired() {
        long removed = repo.deleteByCreatedAtBefore(Instant.now().minus(RETENTION));
        if (removed > 0) {
            log.info("Purged {} expired idempotency records older than {}", removed, RETENTION);
        }
    }
}
