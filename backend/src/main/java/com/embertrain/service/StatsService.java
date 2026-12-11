package com.embertrain.service;

import com.embertrain.entity.RunTelemetry;
import com.embertrain.repository.RunTelemetryRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class StatsService {
    private final RunTelemetryRepository telemetryRepo;
    private final ObjectMapper objectMapper;

    public StatsService(RunTelemetryRepository telemetryRepo, ObjectMapper objectMapper) {
        this.telemetryRepo = telemetryRepo;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> getOverview() {
        // Full-table SQL aggregations for accurate global metrics
        long total = telemetryRepo.count();
        long wins = telemetryRepo.countByWonTrue();
        double winRate = total == 0 ? 0.0 : Math.round((wins * 1000.0) / total) / 10.0;
        double avgTurns = total == 0 ? 0.0 : Math.round(telemetryRepo.averageTurns() * 10.0) / 10.0;
        double avgOverheat = total == 0 ? 0.0 : Math.round(telemetryRepo.averageOverheatTurns() * 10.0) / 10.0;

        // Card pick distribution sampled from latest 100 completed runs
        Map<String, Integer> cardPickCounts = new HashMap<>();
        for (RunTelemetry t : telemetryRepo.findTop100ByOrderByCreatedAtDesc()) {
            try {
                List<String> picks = objectMapper.readValue(t.getPickedCardsJson(), new TypeReference<>() {});
                for (String p : picks) {
                    cardPickCounts.merge(p, 1, Integer::sum);
                }
            } catch (Exception ignored) {}
        }

        List<Map<String, Object>> recentList = telemetryRepo.findTop12ByOrderByCreatedAtDesc().stream().map(t -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("runId", t.getRunId());
            row.put("seed", t.getSeed());
            row.put("moduleId", t.getModuleId());
            row.put("won", t.isWon());
            row.put("durationSec", t.getDurationSec());
            row.put("turns", t.getTurns());
            row.put("overheatTurns", t.getOverheatTurns());
            row.put("finalHp", t.getFinalHp());
            return row;
        }).toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("scope", "ALL_TIME");
        res.put("totalRuns", total);
        res.put("wins", wins);
        res.put("winRate", winRate);
        res.put("avgTurns", avgTurns);
        res.put("avgOverheatTurns", avgOverheat);
        res.put("cardPickCounts", cardPickCounts);
        res.put("recentRuns", recentList);
        return res;
    }
}
