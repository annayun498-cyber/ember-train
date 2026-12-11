package com.embertrain.controller;

import com.embertrain.config.GameConfig;
import com.embertrain.config.GameConfigLoader;
import com.embertrain.dto.ApiDtos.*;
import com.embertrain.entity.PlayerAccount;
import com.embertrain.service.GarageService;
import com.embertrain.service.PlayerAuthService;
import com.embertrain.service.RunService;
import com.embertrain.service.StatsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class GameController {
    private final GameConfigLoader configLoader;
    private final PlayerAuthService authService;
    private final GarageService garageService;
    private final RunService runService;
    private final StatsService statsService;

    public GameController(
            GameConfigLoader configLoader,
            PlayerAuthService authService,
            GarageService garageService,
            RunService runService,
            StatsService statsService
    ) {
        this.configLoader = configLoader;
        this.authService = authService;
        this.garageService = garageService;
        this.runService = runService;
        this.statsService = statsService;
    }

    @GetMapping("/config")
    public GameConfig getConfig() {
        return configLoader.getConfig();
    }

    @PostMapping("/auth/guest")
    public Map<String, Object> createGuest(@Valid @RequestBody(required = false) CreateGuestRequest body) {
        String nickname = body != null ? body.nickname() : null;
        PlayerAccount acc = authService.createGuest(nickname);
        Map<String, Object> garage = garageService.getGarageState(acc);
        garage.put("token", acc.getToken());
        return garage;
    }

    @GetMapping("/garage")
    public Map<String, Object> getGarage(@RequestHeader("X-Player-Token") String token) {
        PlayerAccount acc = authService.requirePlayer(token);
        return garageService.getGarageState(acc);
    }

    @PutMapping("/garage/deck")
    public Map<String, Object> updateDeck(
            @RequestHeader("X-Player-Token") String token,
            @Valid @RequestBody UpdateDeckRequest body
    ) {
        PlayerAccount acc = authService.requirePlayer(token);
        return garageService.updateDeckAndModule(acc, body.deckIds(), body.selectedModuleId());
    }

    @PostMapping("/garage/modules/{moduleId}/upgrade")
    public Map<String, Object> upgradeModule(
            @RequestHeader("X-Player-Token") String token,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idemKey,
            @PathVariable String moduleId
    ) {
        PlayerAccount acc = authService.requirePlayer(token);
        return garageService.unlockOrUpgradeModule(acc, moduleId, idemKey);
    }

    @PostMapping("/garage/packs/open")
    public Map<String, Object> openPack(
            @RequestHeader("X-Player-Token") String token,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idemKey
    ) {
        PlayerAccount acc = authService.requirePlayer(token);
        return garageService.openCardPack(acc, idemKey);
    }

    @PostMapping("/runs")
    public Map<String, Object> startRun(
            @RequestHeader("X-Player-Token") String token,
            @Valid @RequestBody(required = false) StartRunRequest body
    ) {
        PlayerAccount acc = authService.requirePlayer(token);
        Long seed = body != null ? body.seed() : null;
        return runService.startRun(acc, seed);
    }

    @GetMapping("/runs/{runId}")
    public Map<String, Object> getRun(
            @RequestHeader("X-Player-Token") String token,
            @PathVariable String runId
    ) {
        PlayerAccount acc = authService.requirePlayer(token);
        return runService.getRun(acc, runId);
    }

    @PostMapping("/runs/{runId}/actions")
    public Map<String, Object> applyAction(
            @RequestHeader("X-Player-Token") String token,
            @PathVariable String runId,
            @Valid @RequestBody ActionRequest body
    ) {
        PlayerAccount acc = authService.requirePlayer(token);
        return runService.applyAction(acc, runId, body);
    }

    @GetMapping("/stats/overview")
    public Map<String, Object> getStatsOverview() {
        return statsService.getOverview();
    }
}
