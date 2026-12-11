package com.embertrain.service;

import com.embertrain.config.GameConfig;
import com.embertrain.config.GameConfigLoader;
import com.embertrain.entity.GameRun;
import com.embertrain.entity.PlayerAccount;
import com.embertrain.repository.GameRunRepository;
import com.embertrain.repository.PlayerAccountRepository;
import com.embertrain.service.cache.IdempotencyStore;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class GarageService {
    private static final int PACK_COST = 3;

    private final PlayerAccountRepository playerRepo;
    private final GameRunRepository runRepo;
    private final IdempotencyStore idemStore;
    private final GameConfigLoader configLoader;
    private final ObjectMapper objectMapper;

    public GarageService(
            PlayerAccountRepository playerRepo,
            GameRunRepository runRepo,
            IdempotencyStore idemStore,
            GameConfigLoader configLoader,
            ObjectMapper objectMapper
    ) {
        this.playerRepo = playerRepo;
        this.runRepo = runRepo;
        this.idemStore = idemStore;
        this.configLoader = configLoader;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> getGarageState(PlayerAccount acc) {
        try {
            List<String> unlocked = objectMapper.readValue(acc.getUnlockedCardsJson(), new TypeReference<>() {});
            List<String> deck = objectMapper.readValue(acc.getPresetDeckJson(), new TypeReference<>() {});
            Map<String, Integer> modules = objectMapper.readValue(acc.getModuleLevelsJson(), new TypeReference<>() {});
            String activeRunId = runRepo.findFirstByPlayerIdAndStatusOrderByCreatedAtDesc(acc.getId(), "ACTIVE")
                    .map(GameRun::getId).orElse(null);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("playerId", acc.getId());
            res.put("nickname", acc.getNickname());
            res.put("supplies", acc.getSupplies());
            res.put("selectedModuleId", acc.getSelectedModuleId());
            res.put("unlockedCards", unlocked);
            res.put("moduleLevels", modules);
            res.put("presetDeck", deck);
            res.put("activeRunId", activeRunId);
            return res;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse garage state", e);
        }
    }

    @Transactional
    public Map<String, Object> updateDeckAndModule(PlayerAccount acc, List<String> deckIds, String selectedModuleId) {
        GameConfig cfg = configLoader.getConfig();
        try {
            Set<String> unlocked = new HashSet<>(objectMapper.readValue(acc.getUnlockedCardsJson(), new TypeReference<List<String>>() {}));
            Map<String, Integer> moduleLevels = objectMapper.readValue(acc.getModuleLevelsJson(), new TypeReference<>() {});

            if (deckIds != null) {
                validateDeck(cfg, unlocked, deckIds);
                acc.setPresetDeckJson(objectMapper.writeValueAsString(deckIds));
            }
            if (selectedModuleId != null) {
                if (!"none".equals(selectedModuleId)) {
                    if (cfg.getModule(selectedModuleId) == null) {
                        throw new IllegalArgumentException("Unknown module: " + selectedModuleId);
                    }
                    if (moduleLevels.getOrDefault(selectedModuleId, 0) < 1) {
                        throw new IllegalStateException("Module not unlocked yet: " + selectedModuleId);
                    }
                }
                acc.setSelectedModuleId(selectedModuleId);
            }
            playerRepo.save(acc);
            return getGarageState(acc);
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to update deck", e);
        }
    }

    public void validateDeck(GameConfig cfg, Set<String> unlocked, List<String> deckIds) {
        if (deckIds.size() != 8) {
            throw new IllegalArgumentException("起始牌组必须固定为 8 张");
        }
        int weapons = 0, defenses = 0, boilers = 0, highTier = 0;
        Map<String, Integer> counts = new HashMap<>();
        for (String id : deckIds) {
            GameConfig.CardDef def = cfg.getCard(id);
            if (def == null) throw new IllegalArgumentException("未知卡牌: " + id);
            if (!unlocked.contains(id)) throw new IllegalArgumentException("尚未解锁卡牌: " + def.getName());
            int c = counts.merge(id, 1, Integer::sum);
            if (c > 2) throw new IllegalArgumentException("同名卡牌最多带 2 张: " + def.getName());
            if (def.isHighTier()) highTier++;
            switch (def.getCategory()) {
                case "weapon" -> weapons++;
                case "defense" -> defenses++;
                case "boiler" -> boilers++;
            }
        }
        if (weapons != 3 || defenses != 2 || boilers != 3) {
            throw new IllegalArgumentException("编组必须满足 3 武器 / 2 防御 / 3 锅炉");
        }
        if (highTier > 1) {
            throw new IllegalArgumentException("高阶牌最多携带 1 张");
        }
    }

    @Transactional
    public Map<String, Object> unlockOrUpgradeModule(PlayerAccount acc, String moduleId, String idempotencyKey) {
        boolean hasKey = idempotencyKey != null && !idempotencyKey.isBlank();
        if (hasKey) {
            Optional<String> existing = idemStore.getResponse(idempotencyKey);
            if (existing.isPresent()) {
                return readJsonMap(existing.get());
            }
            if (!idemStore.tryAcquire(idempotencyKey)) {
                throw new IllegalStateException("相同请求正在处理中，请勿重复提交");
            }
        }
        GameConfig.ModuleDef def = configLoader.getConfig().getModule(moduleId);
        if (def == null) {
            if (hasKey) idemStore.releaseOnFailure(idempotencyKey);
            throw new IllegalArgumentException("未知模块: " + moduleId);
        }

        try {
            Map<String, Integer> levels = objectMapper.readValue(acc.getModuleLevelsJson(), new TypeReference<>() {});
            int cur = levels.getOrDefault(moduleId, 0);
            if (cur >= 2) throw new IllegalStateException("该模块已升至最高级（Lv2）");
            int cost = cur == 0 ? def.getUnlockCost() : def.getUpgradeCost();
            if (acc.getSupplies() < cost) throw new IllegalStateException("物资不足，需要 " + cost + " 份物资");

            acc.setSupplies(acc.getSupplies() - cost);
            levels.put(moduleId, cur + 1);
            acc.setModuleLevelsJson(objectMapper.writeValueAsString(levels));
            if (cur == 0 && "none".equals(acc.getSelectedModuleId())) {
                acc.setSelectedModuleId(moduleId);
            }
            playerRepo.saveAndFlush(acc);

            Map<String, Object> res = getGarageState(acc);
            res.put("upgradedModuleId", moduleId);
            res.put("newLevel", cur + 1);
            if (hasKey) idemStore.saveResponse(idempotencyKey, acc.getId(), objectMapper.writeValueAsString(res));
            return res;
        } catch (IllegalArgumentException | IllegalStateException e) {
            if (hasKey) idemStore.releaseOnFailure(idempotencyKey);
            throw e;
        } catch (Exception e) {
            if (hasKey) idemStore.releaseOnFailure(idempotencyKey);
            if (e instanceof RuntimeException re) throw re;
            throw new RuntimeException("Module upgrade failed", e);
        }
    }

    @Transactional
    public Map<String, Object> openCardPack(PlayerAccount acc, String idempotencyKey) {
        boolean hasKey = idempotencyKey != null && !idempotencyKey.isBlank();
        if (hasKey) {
            Optional<String> existing = idemStore.getResponse(idempotencyKey);
            if (existing.isPresent()) {
                return readJsonMap(existing.get());
            }
            if (!idemStore.tryAcquire(idempotencyKey)) {
                throw new IllegalStateException("相同开包请求正在处理中，请勿重复提交");
            }
        }
        GameConfig cfg = configLoader.getConfig();
        try {
            List<String> unlocked = new ArrayList<>(objectMapper.readValue(acc.getUnlockedCardsJson(), new TypeReference<List<String>>() {}));
            List<String> locked = cfg.getRewardPoolIds().stream().filter(id -> !unlocked.contains(id)).toList();
            if (locked.isEmpty()) throw new IllegalStateException("所有卡包卡牌均已解锁");
            if (acc.getSupplies() < PACK_COST) throw new IllegalStateException("物资不足，开包需要 " + PACK_COST + " 份物资");

            acc.setSupplies(acc.getSupplies() - PACK_COST);
            String newlyUnlocked = locked.get(new Random().nextInt(locked.size()));
            unlocked.add(newlyUnlocked);
            acc.setUnlockedCardsJson(objectMapper.writeValueAsString(unlocked));
            playerRepo.saveAndFlush(acc);

            Map<String, Object> res = getGarageState(acc);
            res.put("unlockedCardId", newlyUnlocked);
            res.put("unlockedCardName", cfg.getCard(newlyUnlocked).getName());
            if (hasKey) idemStore.saveResponse(idempotencyKey, acc.getId(), objectMapper.writeValueAsString(res));
            return res;
        } catch (IllegalArgumentException | IllegalStateException e) {
            if (hasKey) idemStore.releaseOnFailure(idempotencyKey);
            throw e;
        } catch (Exception e) {
            if (hasKey) idemStore.releaseOnFailure(idempotencyKey);
            if (e instanceof RuntimeException re) throw re;
            throw new RuntimeException("Open pack failed", e);
        }
    }

    private Map<String, Object> readJsonMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
