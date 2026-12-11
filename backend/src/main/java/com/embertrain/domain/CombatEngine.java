package com.embertrain.domain;

import com.embertrain.config.GameConfig;
import com.embertrain.domain.RunModels.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure, deterministic, server-authoritative combat & run state machine for Ember Train v2.
 */
@Component
public class CombatEngine {

    public int getBoilerDamage(int heat) {
        if (heat >= 90) return 6;
        if (heat >= 70) return 3;
        return 0;
    }

    public boolean isComboActive(GameConfig.CardDef def, BattleState battle) {
        if (def.getCombo() == null) return false;
        return switch (def.getCombo()) {
            case "prev_heat_up" -> battle.isLastCardRaisedHeat();
            case "block_at_least_6" -> battle.getBlock() >= 6;
            case "heat_at_least_90" -> battle.getHeat() >= 90;
            default -> false;
        };
    }

    public DamageResult computeCardDamage(CardInstance inst, GameConfig config, BattleState battle) {
        GameConfig.CardDef def = config.getCard(inst.getId());
        if (def == null || def.getDamage() <= 0) {
            return new DamageResult(0, false, false, false);
        }
        int base = def.getDamage() + (inst.isUpgraded() ? 2 : 0);
        boolean boosted = def.isBoostable() && battle.getHeat() >= 60;
        if (boosted) {
            base = (int) Math.round(base * 1.5);
        }
        boolean combo = isComboActive(def, battle);
        if (combo) {
            base += def.getComboBonus();
        }
        boolean exposed = battle.getEnemy().isExposed();
        if (exposed) {
            base = (int) Math.round(base * 1.25);
        }
        return new DamageResult(base, boosted, combo, exposed);
    }

    public RunState createRun(GameConfig config, List<String> deckIds, String moduleId, int moduleLevel, long seed) {
        RunState state = new RunState();
        state.setSeed(seed);
        state.setModuleId(moduleId);
        state.setModuleLevel(moduleLevel);

        int maxHp = 42;
        if ("reinforced_hull".equals(moduleId) && moduleLevel >= 1) {
            maxHp = moduleLevel >= 2 ? 48 : 46;
        }
        state.setMaxHp(maxHp);
        state.setHp(maxHp);

        List<CardInstance> deck = new ArrayList<>();
        for (String cardId : deckIds) {
            deck.add(new CardInstance(state.allocateUid(), cardId, false));
        }
        state.setDeck(deck);

        startStage(state, config, 0);
        return state;
    }

    private SeededRng nextRng(RunState state, int salt) {
        state.setRngStep(state.getRngStep() + 1);
        return new SeededRng(state.getSeed() + state.getStageIndex() * 1009L + state.getRngStep() * 37L + salt);
    }

    public void startStage(RunState state, GameConfig config, int stageIndex) {
        GameConfig.StageDef stageDef = config.getStages().get(stageIndex);
        SeededRng rng = nextRng(state, 1);

        List<CardInstance> copies = state.getDeck().stream().map(CardInstance::copy).toList();
        List<CardInstance> drawPile = rng.shuffle(copies);

        BattleState b = new BattleState();
        b.setTurn(1);
        b.setEnergy(3);
        b.setMaxEnergy(3);
        b.setBlock(0);
        b.setHeat(("pressurized_car".equals(state.getModuleId()) && state.getModuleLevel() >= 1) ? 60 : 50);
        b.setDrawPile(new ArrayList<>(drawPile));
        b.setHand(new ArrayList<>());
        b.setDiscardPile(new ArrayList<>());
        b.setExhaustPile(new ArrayList<>());

        EnemyState enemy = new EnemyState();
        enemy.setName(stageDef.getEnemyName());
        enemy.setLocation(stageDef.getLocation());
        enemy.setArt(stageDef.getArt());
        enemy.setHp(stageDef.getMaxHp());
        enemy.setMaxHp(stageDef.getMaxHp());
        enemy.setArmor(0);
        enemy.setMaxArmor(stageDef.getMaxArmor());
        enemy.setIntentIndex(0);
        enemy.setExposed(false);
        enemy.setPattern(stageDef.getPattern());
        b.setEnemy(enemy);

        state.setStageIndex(stageIndex);
        state.setPhase("battle");
        state.setBattle(b);

        drawCards(state, 5);
    }

    public int drawCards(RunState state, int count) {
        BattleState b = state.getBattle();
        int drawn = 0;
        for (int i = 0; i < count; i++) {
            if (b.getDrawPile().isEmpty()) {
                if (b.getDiscardPile().isEmpty()) break;
                SeededRng rng = nextRng(state, 7);
                b.setDrawPile(new ArrayList<>(rng.shuffle(b.getDiscardPile())));
                b.setDiscardPile(new ArrayList<>());
            }
            CardInstance card = b.getDrawPile().remove(b.getDrawPile().size() - 1);
            b.getHand().add(card);
            drawn++;
        }
        return drawn;
    }

    public List<GameEvent> playCard(RunState state, GameConfig config, int handIndex) {
        List<GameEvent> events = new ArrayList<>();
        if (!"battle".equals(state.getPhase())) {
            throw new IllegalStateException("Not in battle phase");
        }
        BattleState b = state.getBattle();
        if (handIndex < 0 || handIndex >= b.getHand().size()) {
            throw new IllegalArgumentException("Invalid handIndex: " + handIndex);
        }
        CardInstance inst = b.getHand().get(handIndex);
        GameConfig.CardDef def = config.getCard(inst.getId());
        if (b.getEnergy() < def.getCost()) {
            throw new IllegalStateException("Not enough energy");
        }

        b.setEnergy(b.getEnergy() - def.getCost());
        b.getHand().remove(handIndex);
        state.setCardsPlayed(state.getCardsPlayed() + 1);
        events.add(new GameEvent("CARD_PLAYED")
                .with("cardId", def.getId())
                .with("name", def.getName())
                .with("category", def.getCategory()));

        int heatBefore = b.getHeat();

        // 1. Armor shred before damage
        if (def.getShredArmor() > 0 && b.getEnemy().getArmor() > 0) {
            int shred = Math.min(b.getEnemy().getArmor(), def.getShredArmor());
            b.getEnemy().setArmor(b.getEnemy().getArmor() - shred);
            events.add(new GameEvent("ARMOR_SHRED").with("amount", shred));
        }

        // 2. Damage settled BEFORE heat change
        if (def.getDamage() > 0) {
            DamageResult dmg = computeCardDamage(inst, config, b);
            int remaining = dmg.total();

            if (b.getEnemy().getArmor() > 0) {
                int absorbed = Math.min(b.getEnemy().getArmor(), remaining);
                b.getEnemy().setArmor(b.getEnemy().getArmor() - absorbed);
                remaining -= absorbed;
                events.add(new GameEvent("ENEMY_ARMOR_HIT").with("amount", absorbed));
            }
            if (remaining > 0) {
                b.getEnemy().setHp(Math.max(0, b.getEnemy().getHp() - remaining));
                events.add(new GameEvent("ENEMY_DAMAGED")
                        .with("amount", remaining)
                        .with("boosted", dmg.boosted())
                        .with("combo", dmg.combo())
                        .with("exposed", dmg.exposed()));
            }

            // Pressurized Car Lv2: first boosted attack grants +2 block
            if (dmg.boosted() && "pressurized_car".equals(state.getModuleId())
                    && state.getModuleLevel() >= 2 && !b.isPressurizedLv2UsedThisBattle()) {
                b.setPressurizedLv2UsedThisBattle(true);
                b.setBlock(b.getBlock() + 2);
                events.add(new GameEvent("PLAYER_BLOCK").with("amount", 2).with("source", "增压车厢 Lv2"));
            }
        }

        // 3. Block
        if (def.getBlock() > 0) {
            b.setBlock(b.getBlock() + def.getBlock());
            events.add(new GameEvent("PLAYER_BLOCK").with("amount", def.getBlock()));
        }

        // 4. Heat change AFTER damage & block
        int newHeat = Math.max(0, Math.min(100, heatBefore + def.getHeatDelta()));
        boolean raised = newHeat > heatBefore;
        boolean lowered = newHeat < heatBefore;
        b.setHeat(newHeat);
        b.setLastCardRaisedHeat(raised);

        if (newHeat != heatBefore) {
            events.add(new GameEvent("HEAT_CHANGED").with("from", heatBefore).with("to", newHeat));
        }

        // Condenser Car module bonus on first actual heat drop
        if (lowered && "condenser_car".equals(state.getModuleId())
                && state.getModuleLevel() >= 1 && !b.isCondenserUsedThisBattle()) {
            b.setCondenserUsedThisBattle(true);
            int bonus = state.getModuleLevel() >= 2 ? 6 : 4;
            b.setBlock(b.getBlock() + bonus);
            events.add(new GameEvent("PLAYER_BLOCK").with("amount", bonus).with("source", "冷凝车厢"));
        }

        // 5. Extra energy
        if (def.getEnergyGain() > 0) {
            b.setEnergy(b.getEnergy() + def.getEnergyGain());
            events.add(new GameEvent("ENERGY_GAIN").with("amount", def.getEnergyGain()));
        }

        // 6. Conditional draw (Waste Heat Recovery)
        if (def.getDrawIfOverheat() > 0 && heatBefore >= 70) {
            int drawn = drawCards(state, def.getDrawIfOverheat());
            if (drawn > 0) {
                events.add(new GameEvent("DRAW").with("count", drawn));
            }
        }

        // Move card to discard or exhaust
        if (def.isExhaust()) {
            b.getExhaustPile().add(inst);
        } else {
            b.getDiscardPile().add(inst);
        }

        // Immediate victory check
        if (b.getEnemy().getHp() <= 0) {
            events.add(new GameEvent("ENEMY_DEFEATED"));
            handleBattleWon(state, config);
        }

        return events;
    }

    public List<GameEvent> useCapacitor(RunState state) {
        if (!"battle".equals(state.getPhase()) || state.getStageIndex() != 2) {
            throw new IllegalStateException("Capacitor only available in final battle");
        }
        if (!state.isHasCapacitor() || state.isCapacitorUsed()) {
            throw new IllegalStateException("Capacitor unavailable");
        }
        state.setCapacitorUsed(true);
        state.getBattle().setEnergy(state.getBattle().getEnergy() + 1);
        return List.of(new GameEvent("CAPACITOR_USED").with("amount", 1));
    }

    public List<GameEvent> endTurn(RunState state, GameConfig config) {
        List<GameEvent> events = new ArrayList<>();
        if (!"battle".equals(state.getPhase())) {
            throw new IllegalStateException("Not in battle phase");
        }
        BattleState b = state.getBattle();
        state.setTotalTurns(state.getTotalTurns() + 1);

        // Discard remaining hand
        b.getDiscardPile().addAll(b.getHand());
        b.getHand().clear();

        // 1. Enemy executes displayed intent
        EnemyState enemy = b.getEnemy();
        GameConfig.IntentDef intent = enemy.currentIntent();
        switch (intent.getType()) {
            case "attack" -> {
                int incoming = intent.getValue();
                int blocked = Math.min(b.getBlock(), incoming);
                b.setBlock(b.getBlock() - blocked);
                incoming -= blocked;
                if (blocked > 0) {
                    events.add(new GameEvent("ATTACK_BLOCKED").with("amount", blocked));
                }
                if (incoming > 0) {
                    state.setHp(Math.max(0, state.getHp() - incoming));
                    events.add(new GameEvent("PLAYER_DAMAGED").with("amount", incoming).with("source", enemy.getName()));
                }
            }
            case "armor" -> {
                int gain = Math.min(enemy.getMaxArmor() - enemy.getArmor(), intent.getValue());
                if (gain > 0) {
                    enemy.setArmor(enemy.getArmor() + gain);
                    events.add(new GameEvent("ENEMY_ARMOR_GAIN").with("amount", gain));
                }
            }
            case "vent" -> {
                enemy.setArmor(0);
                enemy.setExposed(true);
                events.add(new GameEvent("BOSS_VENT"));
            }
            case "exposed_idle" -> {
                enemy.setExposed(false);
                events.add(new GameEvent("BOSS_RECOVER"));
            }
        }
        enemy.setIntentIndex((enemy.getIntentIndex() + 1) % enemy.getPattern().size());

        // 2. Boiler damage (ignores block)
        int boilerDmg = getBoilerDamage(b.getHeat());
        if (boilerDmg > 0 && state.getHp() > 0) {
            state.setOverheatTurns(state.getOverheatTurns() + 1);
            state.setHp(Math.max(0, state.getHp() - boilerDmg));
            events.add(new GameEvent("BOILER_DAMAGE").with("amount", boilerDmg));
        }

        if (state.getHp() <= 0) {
            state.setPhase("defeat");
            state.setSuppliesEarned(state.getStagesWon());
            events.add(new GameEvent("DEFEAT").with("suppliesEarned", state.getSuppliesEarned()));
            return events;
        }

        // 3. Next player turn
        b.setTurn(b.getTurn() + 1);
        b.setBlock(0);
        b.setEnergy(b.getMaxEnergy());
        b.setLastCardRaisedHeat(false);
        drawCards(state, 5);
        events.add(new GameEvent("TURN_START").with("turn", b.getTurn()));
        return events;
    }

    private void handleBattleWon(RunState state, GameConfig config) {
        state.setStagesWon(state.getStagesWon() + 1);
        if (state.getStageIndex() == 2) {
            state.setPhase("victory");
            // 1 per battle won (3) + 2 victory bonus = 5 supplies
            state.setSuppliesEarned(state.getStagesWon() + 2);
            return;
        }
        SeededRng rng = nextRng(state, 99);
        List<String> shuffled = rng.shuffle(config.getRewardPoolIds());
        List<CardInstance> options = new ArrayList<>();
        if (state.getStageIndex() == 1) {
            String weaponId = shuffled.stream()
                    .filter(id -> "weapon".equals(config.getCard(id).getCategory()))
                    .findFirst().orElse(shuffled.get(0));
            options.add(new CardInstance(state.allocateUid(), weaponId, true));
            shuffled.stream().filter(id -> !id.equals(weaponId)).limit(2)
                    .forEach(id -> options.add(new CardInstance(state.allocateUid(), id, false)));
        } else {
            shuffled.stream().limit(3)
                    .forEach(id -> options.add(new CardInstance(state.allocateUid(), id, false)));
        }
        state.setRewardOptions(options);
        state.setPhase("reward");
    }

    public List<GameEvent> pickReward(RunState state, GameConfig config, int optionIndex) {
        if (!"reward".equals(state.getPhase())) {
            throw new IllegalStateException("Not in reward phase");
        }
        List<GameEvent> events = new ArrayList<>();
        if (optionIndex >= 0 && optionIndex < state.getRewardOptions().size()) {
            CardInstance picked = state.getRewardOptions().get(optionIndex);
            state.getDeck().add(picked);
            String label = config.getCard(picked.getId()).getName() + (picked.isUpgraded() ? "+" : "");
            state.getPickedCards().add(label);
            events.add(new GameEvent("REWARD_PICKED").with("cardId", picked.getId()).with("upgraded", picked.isUpgraded()));
        }
        state.setRewardOptions(new ArrayList<>());

        if (state.getStageIndex() == 0) {
            startStage(state, config, 1);
        } else {
            state.setPhase("repair");
        }
        return events;
    }

    public List<GameEvent> chooseRepair(RunState state, GameConfig config, String choice, String upgradeUid) {
        if (!"repair".equals(state.getPhase())) {
            throw new IllegalStateException("Not in repair phase");
        }
        List<GameEvent> events = new ArrayList<>();
        switch (choice) {
            case "heal" -> {
                int before = state.getHp();
                state.setHp(Math.min(state.getMaxHp(), before + 8));
                events.add(new GameEvent("REPAIR_HEAL").with("healed", state.getHp() - before));
            }
            case "upgrade" -> {
                CardInstance target = state.getDeck().stream()
                        .filter(c -> c.getUid().equals(upgradeUid) && !c.isUpgraded() && config.getCard(c.getId()).getDamage() > 0)
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Invalid upgrade card uid"));
                target.setUpgraded(true);
                events.add(new GameEvent("REPAIR_UPGRADE").with("cardId", target.getId()));
            }
            case "capacitor" -> {
                state.setHasCapacitor(true);
                events.add(new GameEvent("REPAIR_CAPACITOR"));
            }
            default -> throw new IllegalArgumentException("Invalid repair choice: " + choice);
        }
        startStage(state, config, 2);
        return events;
    }
}
