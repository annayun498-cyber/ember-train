package com.embertrain.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "player_accounts")
public class PlayerAccount {
    @Id
    private String id;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(nullable = false)
    private String nickname;

    @Column(nullable = false)
    private int supplies = 2; // Initial 2 supplies per design

    @Column(nullable = false)
    private String selectedModuleId = "reinforced_hull";

    @Lob
    @Column(nullable = false)
    private String unlockedCardsJson = "[]";

    @Lob
    @Column(nullable = false)
    private String moduleLevelsJson = "{}";

    @Lob
    @Column(nullable = false)
    private String presetDeckJson = "[]";

    @Version
    private Long version;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public int getSupplies() { return supplies; }
    public void setSupplies(int supplies) { this.supplies = supplies; }
    public String getSelectedModuleId() { return selectedModuleId; }
    public void setSelectedModuleId(String selectedModuleId) { this.selectedModuleId = selectedModuleId; }
    public String getUnlockedCardsJson() { return unlockedCardsJson; }
    public void setUnlockedCardsJson(String unlockedCardsJson) { this.unlockedCardsJson = unlockedCardsJson; }
    public String getModuleLevelsJson() { return moduleLevelsJson; }
    public void setModuleLevelsJson(String moduleLevelsJson) { this.moduleLevelsJson = moduleLevelsJson; }
    public String getPresetDeckJson() { return presetDeckJson; }
    public void setPresetDeckJson(String presetDeckJson) { this.presetDeckJson = presetDeckJson; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
