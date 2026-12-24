package com.embertrain.service;

import com.embertrain.config.GameConfig;
import com.embertrain.config.GameConfigLoader;
import com.embertrain.domain.CombatEngine;
import com.embertrain.domain.RunModels.GameEvent;
import com.embertrain.domain.RunModels.RunState;
import com.embertrain.dto.ApiDtos.ActionRequest;
import com.embertrain.entity.GameRun;
import com.embertrain.entity.PlayerAccount;
import com.embertrain.entity.RunActionLog;
import com.embertrain.entity.RunTelemetry;
import com.embertrain.repository.GameRunRepository;
import com.embertrain.repository.PlayerAccountRepository;
import com.embertrain.repository.RunActionLogRepository;
import com.embertrain.repository.RunTelemetryRepository;
import com.embertrain.service.cache.ActiveRunCache;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class RunService {
    private final GameRunRepository runRepo;
    private final RunActionLogRepository logRepo;
    private final RunTelemetryRepository telemetryRepo;
    private final PlayerAccountRepository playerRepo;
    private final GameConfigLoader configLoader;
    private final CombatEngine engine;
    private final ActiveRunCache runCache;
    private final ObjectMapper objectMapper;

    public RunService(
            GameRunRepository runRepo,
            RunActionLogRepository logRepo,
            RunTelemetryRepository telemetryRepo,
            PlayerAccountRepository playerRepo,
            GameConfigLoader configLoader,
            CombatEngine engine,
            ActiveRunCache runCache,
            ObjectMapper objectMapper
    ) {
        this.runRepo = runRepo;
        this.logRepo = logRepo;
        this.telemetryRepo = telemetryRepo;
        this.playerRepo = playerRepo;
        this.configLoader = configLoader;
        this.engine = engine;
        this.runCache = runCache;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Map<String, Object> startRun(PlayerAccount acc, Long customSeed) {
        GameConfig cfg = configLoader.getConfig();
        // Abandon any previous active run for this player
        runRepo.findFirstByPlayerIdAndStatusOrderByCreatedAtDesc(acc.getId(), "ACTIVE")
                .ifPresent(old -> {
                    old.setStatus("ABANDONED");
                    old.setFinishedAt(Instant.now());
                    runRepo.save(old);
                    syncCacheAfterCommit(old.getId(), null, false);
                });

        try {
            List<String> deckIds = objectMapper.readValue(acc.getPresetDeckJson(), new TypeReference<>() {});
            Map<String, Integer> moduleLevels = objectMapper.readValue(acc.getModuleLevelsJson(), new TypeReference<>() {});
            String moduleId = acc.getSelectedModuleId();
            int moduleLevel = "none".equals(moduleId) ? 0 : moduleLevels.getOrDefault(moduleId, 0);
            long seed = (customSeed != null && customSeed > 0) ? customSeed : (100000L + new Random().nextInt(900000));

            RunState state = engine.createRun(cfg, deckIds, moduleId, moduleLevel, seed);

            GameRun run = new GameRun();
            run.setId("run_" + UUID.randomUUID().toString().substring(0, 8));
            run.setPlayerId(acc.getId());
            run.setSeed(seed);
            run.setStatus("ACTIVE");
            run.setActionSeq(0);
            String stateJson = objectMapper.writeValueAsString(state);
            run.setStateJson(stateJson);
            runRepo.save(run);
            syncCacheAfterCommit(run.getId(), stateJson, true);

            return buildRunResponse(run, state, List.of());
        } catch (Exception e) {
            throw new RuntimeException("Failed to start run", e);
        }
    }

    public Map<String, Object> getRun(PlayerAccount acc, String runId) {
        GameRun run = requireOwnedRun(acc, runId);
        RunState state = readState(run);
        return buildRunResponse(run, state, List.of());
    }

    @Transactional
    public Map<String, Object> applyAction(PlayerAccount acc, String runId, ActionRequest req) {
        GameRun run = requireOwnedRun(acc, runId);
        if (!"ACTIVE".equals(run.getStatus())) {
            throw new IllegalStateException("该对局已结束");
        }
        if (req.expectedSeq() != null && req.expectedSeq() != run.getActionSeq()) {
            throw new IllegalStateException("操作序号过期（请勿并发重复点击），当前 seq=" + run.getActionSeq());
        }

        String type = req.type();
        RunState state = readState(run);
        GameConfig cfg = configLoader.getConfig();

        List<GameEvent> events = switch (type) {
            case "PLAY_CARD" -> {
                if (req.handIndex() == null) throw new IllegalArgumentException("PLAY_CARD 缺少 handIndex");
                yield engine.playCard(state, cfg, req.handIndex());
            }
            case "END_TURN" -> engine.endTurn(state, cfg);
            case "USE_CAPACITOR" -> engine.useCapacitor(state);
            case "PICK_REWARD" -> {
                if (req.optionIndex() == null) throw new IllegalArgumentException("PICK_REWARD 缺少 optionIndex");
                yield engine.pickReward(state, cfg, req.optionIndex());
            }
            case "CHOOSE_REPAIR" -> {
                if (req.choice() == null || req.choice().isBlank()) {
                    throw new IllegalArgumentException("CHOOSE_REPAIR 缺少 choice");
                }
                yield engine.chooseRepair(state, cfg, req.choice(), req.upgradeUid());
            }
            default -> throw new IllegalArgumentException("Unknown action type: " + type);
        };

        int nextSeq = run.getActionSeq() + 1;
        run.setActionSeq(nextSeq);

        // Log action for audit/replay
        try {
            RunActionLog log = new RunActionLog();
            log.setRunId(run.getId());
            log.setSeq(nextSeq);
            log.setActionType(type);
            log.setPayloadJson(objectMapper.writeValueAsString(req));
            logRepo.save(log);

            // Settle supplies & telemetry on victory or defeat
            if (("victory".equals(state.getPhase()) || "defeat".equals(state.getPhase())) && !state.isSettled()) {
                state.setSettled(true);
                run.setStatus("victory".equals(state.getPhase()) ? "VICTORY" : "DEFEAT");
                run.setFinishedAt(Instant.now());

                if (state.getSuppliesEarned() > 0) {
                    acc.setSupplies(acc.getSupplies() + state.getSuppliesEarned());
                    playerRepo.save(acc);
                }

                RunTelemetry tel = new RunTelemetry();
                tel.setRunId(run.getId());
                tel.setPlayerId(acc.getId());
                tel.setSeed(run.getSeed());
                tel.setModuleId(state.getModuleId() != null ? state.getModuleId() : "none");
                tel.setWon("victory".equals(state.getPhase()));
                tel.setDurationSec((int) Math.max(1, Duration.between(run.getCreatedAt(), run.getFinishedAt()).getSeconds()));
                tel.setTurns(state.getTotalTurns());
                tel.setOverheatTurns(state.getOverheatTurns());
                tel.setFinalHp(state.getHp());
                tel.setPickedCardsJson(objectMapper.writeValueAsString(state.getPickedCards()));
                telemetryRepo.save(tel);
            }

            String updatedJson = objectMapper.writeValueAsString(state);
            run.setStateJson(updatedJson);
            runRepo.save(run);
            syncCacheAfterCommit(run.getId(), updatedJson, "ACTIVE".equals(run.getStatus()));
            return buildRunResponse(run, state, events);
        } catch (Exception e) {
            throw new RuntimeException("Failed to persist action", e);
        }
    }

    private void syncCacheAfterCommit(String runId, String stateJson, boolean active) {
        Runnable cacheOp = active
                ? () -> runCache.put(runId, stateJson)
                : () -> runCache.evict(runId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cacheOp.run();
                }
            });
        } else {
            cacheOp.run();
        }
    }

    private GameRun requireOwnedRun(PlayerAccount acc, String runId) {
        GameRun run = runRepo.findById(runId)
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));
        if (!run.getPlayerId().equals(acc.getId())) {
            throw new IllegalArgumentException("Run does not belong to current player");
        }
        return run;
    }

    private RunState readState(GameRun run) {
        try {
            String json = runCache.get(run.getId()).orElseGet(() -> {
                if ("ACTIVE".equals(run.getStatus())) {
                    runCache.put(run.getId(), run.getStateJson());
                }
                return run.getStateJson();
            });
            return objectMapper.readValue(json, RunState.class);
        } catch (Exception e) {
            throw new RuntimeException("Corrupt run state", e);
        }
    }

    private Map<String, Object> buildRunResponse(GameRun run, RunState state, List<GameEvent> events) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("runId", run.getId());
        res.put("status", run.getStatus());
        res.put("actionSeq", run.getActionSeq());
        res.put("state", state);
        res.put("events", events);
        return res;
    }
}
