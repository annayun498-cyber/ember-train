package com.embertrain.repository;

import com.embertrain.entity.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, String> {
    long deleteByCreatedAtBefore(Instant cutoff);
}
