package com.embertrain.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "game_runs")
public class GameRun {
    @Id
    private String id;

    @Column(nullable = false)
    private String playerId;

    @Column(nullable = false)
    private long seed;

    @Column(nullable = false)
    private String status; // ACTIVE | VICTORY | DEFEAT | ABANDONED

    @Column(nullable = false)
    private int actionSeq = 0;

    @Lob
    @Column(nullable = false)
    private String stateJson;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant finishedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public long getSeed() { return seed; }
    public void setSeed(long seed) { this.seed = seed; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getActionSeq() { return actionSeq; }
    public void setActionSeq(int actionSeq) { this.actionSeq = actionSeq; }
    public String getStateJson() { return stateJson; }
    public void setStateJson(String stateJson) { this.stateJson = stateJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
}
