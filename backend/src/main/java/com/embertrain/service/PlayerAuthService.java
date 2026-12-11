package com.embertrain.service;

import com.embertrain.config.GameConfigLoader;
import com.embertrain.entity.PlayerAccount;
import com.embertrain.repository.PlayerAccountRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PlayerAuthService {
    private final PlayerAccountRepository playerRepo;
    private final GameConfigLoader configLoader;
    private final ObjectMapper objectMapper;

    public PlayerAuthService(PlayerAccountRepository playerRepo, GameConfigLoader configLoader, ObjectMapper objectMapper) {
        this.playerRepo = playerRepo;
        this.configLoader = configLoader;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PlayerAccount createGuest(String nickname) {
        PlayerAccount acc = new PlayerAccount();
        acc.setId("p_" + UUID.randomUUID().toString().substring(0, 8));
        acc.setToken(UUID.randomUUID().toString().replace("-", ""));
        acc.setNickname((nickname != null && !nickname.isBlank()) ? nickname.trim() : "列车长-" + acc.getId().substring(2, 6));
        acc.setSupplies(3); // Enough to test 1 unlock or pack open right away
        acc.setSelectedModuleId("none");
        try {
            List<String> starter = configLoader.getConfig().getStarterDeckIds();
            Set<String> starterSet = new LinkedHashSet<>(starter);
            acc.setUnlockedCardsJson(objectMapper.writeValueAsString(starterSet));
            acc.setPresetDeckJson(objectMapper.writeValueAsString(starter));
            acc.setModuleLevelsJson("{}");
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize guest account", e);
        }
        return playerRepo.save(acc);
    }

    public PlayerAccount requirePlayer(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Missing X-Player-Token header");
        }
        return playerRepo.findByToken(token)
                .orElseThrow(() -> new IllegalArgumentException("Invalid player token"));
    }
}
