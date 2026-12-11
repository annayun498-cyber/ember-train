package com.embertrain.repository;

import com.embertrain.entity.RunTelemetry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RunTelemetryRepository extends JpaRepository<RunTelemetry, String> {
    long countByWonTrue();

    @Query("SELECT COALESCE(AVG(t.turns), 0) FROM RunTelemetry t")
    double averageTurns();

    @Query("SELECT COALESCE(AVG(t.overheatTurns), 0) FROM RunTelemetry t")
    double averageOverheatTurns();

    List<RunTelemetry> findTop12ByOrderByCreatedAtDesc();

    List<RunTelemetry> findTop100ByOrderByCreatedAtDesc();
}
