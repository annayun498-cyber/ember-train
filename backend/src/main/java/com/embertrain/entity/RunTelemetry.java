package com.embertrain.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "run_telemetry")
public class RunTelemetry {
    @Id
    private String runId;

    @Column(nullable = false)
    private String playerId;

    @Column(nullable = false)
    private long seed;

    @Column(nullable = false)
    private String moduleId;

    @Column(nullable = false)
    private boolean won;

    @Column(nullable = false)
    private int durationSec;

    @Column(nullable = false)
    private int turns;

    @Column(nullable = false)
    private int overheatTurns;

    @Column(nullable = false)
    private int finalHp;

    @Lob
    @Column(nullable = false)
    private String pickedCardsJson = "[]";

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public String getRunId() { return runId; }
    public void setRunId(String runId) { this.runId = runId; }
    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public long getSeed() { return seed; }
    public void setSeed(long seed) { this.seed = seed; }
    public String getModuleId() { return moduleId; }
    public void setModuleId(String moduleId) { this.moduleId = moduleId; }
    public boolean isWon() { return won; }
    public void setWon(boolean won) { this.won = won; }
    public int getDurationSec() { return durationSec; }
    public void setDurationSec(int durationSec) { this.durationSec = durationSec; }
    public int getTurns() { return turns; }
    public void setTurns(int turns) { this.turns = turns; }
    public int getOverheatTurns() { return overheatTurns; }
    public void setOverheatTurns(int overheatTurns) { this.overheatTurns = overheatTurns; }
    public int getFinalHp() { return finalHp; }
    public void setFinalHp(int finalHp) { this.finalHp = finalHp; }
    public String getPickedCardsJson() { return pickedCardsJson; }
    public void setPickedCardsJson(String pickedCardsJson) { this.pickedCardsJson = pickedCardsJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
