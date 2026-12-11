package com.embertrain.domain;

import com.embertrain.config.GameConfig;
import com.embertrain.config.GameConfigLoader;
import com.embertrain.domain.RunModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CombatEngineTest {

    private static GameConfig config;
    private static CombatEngine engine;

    @BeforeAll
    static void setup() throws Exception {
        config = new GameConfigLoader(new ObjectMapper()).getConfig();
        engine = new CombatEngine();
    }

    @Test
    void testSafeBoostRegulatorIntoSteamCannon() {
        RunState run = engine.createRun(config, config.getStarterDeckIds(), "none", 0, 123456L);
        BattleState b = run.getBattle();
        b.setHeat(50);
        b.setEnergy(3);
        b.setHand(new ArrayList<>(List.of(
                new CardInstance("u1", "regulator", false),
                new CardInstance("u2", "steam_cannon", false)
        )));

        engine.playCard(run, config, 0); // 50 -> 60, +4 block
        assertEquals(60, b.getHeat());
        assertEquals(4, b.getBlock());
        assertTrue(b.isLastCardRaisedHeat());

        List<GameEvent> evs = engine.playCard(run, config, 0); // Steam Cannon: 11*1.5=17 + 3 combo = 20
        GameEvent dmg = evs.stream().filter(e -> "ENEMY_DAMAGED".equals(e.getType())).findFirst().orElseThrow();
        assertEquals(20, dmg.getData().get("amount"));
        assertEquals(0, engine.getBoilerDamage(b.getHeat()));
    }

    @Test
    void testMaxHeat100DoesNotTriggerSteamCannonCombo() {
        RunState run = engine.createRun(config, config.getStarterDeckIds(), "none", 0, 123456L);
        BattleState b = run.getBattle();
        b.setHeat(100);
        b.setEnergy(3);
        b.setHand(new ArrayList<>(List.of(
                new CardInstance("u1", "shovel_coal", false),
                new CardInstance("u2", "steam_cannon", false)
        )));

        engine.playCard(run, config, 0); // Still 100 -> heat did NOT actually rise
        assertEquals(100, b.getHeat());
        assertFalse(b.isLastCardRaisedHeat());

        DamageResult res = engine.computeCardDamage(b.getHand().get(0), config, b);
        assertFalse(res.combo());
        assertEquals(17, res.total()); // Boosted 17, no +3 combo
    }

    @Test
    void testOverpressureJetAt90HeatWithBossCoreExposedRounding() {
        RunState run = engine.createRun(config, config.getStarterDeckIds(), "none", 0, 123456L);
        BattleState b = run.getBattle();
        b.setHeat(90);
        b.getEnemy().setExposed(true);

        // Base 15 -> boosted round(22.5)=23 -> +7 combo = 30 -> exposed round(30*1.25)=38
        DamageResult res = engine.computeCardDamage(new CardInstance("u1", "overpressure_jet", false), config, b);
        assertEquals(38, res.total());
        assertTrue(res.boosted());
        assertTrue(res.combo());
        assertTrue(res.exposed());
    }

    @Test
    void testArmorPiercerShredsBeforeDamage() {
        RunState run = engine.createRun(config, config.getStarterDeckIds(), "none", 0, 123456L);
        BattleState b = run.getBattle();
        b.setHeat(60); // boosted -> 9*1.5 = 14
        b.setEnergy(3);
        b.getEnemy().setHp(40);
        b.getEnemy().setArmor(8);
        b.setHand(new ArrayList<>(List.of(new CardInstance("u1", "armor_piercer", false))));

        engine.playCard(run, config, 0);
        assertEquals(0, b.getEnemy().getArmor());
        assertEquals(26, b.getEnemy().getHp()); // 40 - 14 = 26
    }

    @Test
    void testOverloadCoilExhaustsAndGrantsEnergy() {
        RunState run = engine.createRun(config, config.getStarterDeckIds(), "none", 0, 123456L);
        BattleState b = run.getBattle();
        b.setHeat(50);
        b.setEnergy(3);
        b.setHand(new ArrayList<>(List.of(new CardInstance("u1", "overload_coil", false))));

        engine.playCard(run, config, 0);
        assertEquals(70, b.getHeat());
        assertEquals(4, b.getEnergy());
        assertEquals(1, b.getExhaustPile().size());
        assertEquals(0, b.getDiscardPile().size());
    }

    @Test
    void testCondenserCarGrantsExtraBlockOnlyOnFirstHeatDrop() {
        RunState run = engine.createRun(config, config.getStarterDeckIds(), "condenser_car", 2, 123456L);
        BattleState b = run.getBattle();
        b.setHeat(70);
        b.setEnergy(3);
        b.setHand(new ArrayList<>(List.of(
                new CardInstance("u1", "relief_valve", false),
                new CardInstance("u2", "relief_valve", false)
        )));

        engine.playCard(run, config, 0); // 6 block + 6 Lv2 condenser = 12
        assertEquals(12, b.getBlock());
        engine.playCard(run, config, 0); // second drop: only 6 block -> total 18
        assertEquals(18, b.getBlock());
    }

    @Test
    void test24HpKillSkipsEnemyAttackAndBoilerDamage() {
        RunState run = engine.createRun(config, config.getStarterDeckIds(), "none", 0, 123456L);
        BattleState b = run.getBattle();
        b.setHeat(50);
        b.setEnergy(3);
        b.getEnemy().setHp(24);
        b.setHand(new ArrayList<>(List.of(
                new CardInstance("u1", "shovel_coal", false),
                new CardInstance("u2", "steam_cannon", false)
        )));

        engine.playCard(run, config, 0); // 4 dmg, heat -> 70
        engine.playCard(run, config, 0); // 20 dmg -> enemy 0 HP!
        assertEquals("reward", run.getPhase());
        assertEquals(42, run.getHp()); // Took zero enemy or boiler damage
    }

    @Test
    void testDeterministicSeedProducesIdenticalOpeningHands() {
        RunState r1 = engine.createRun(config, config.getStarterDeckIds(), "none", 0, 888888L);
        RunState r2 = engine.createRun(config, config.getStarterDeckIds(), "none", 0, 888888L);
        List<String> h1 = r1.getBattle().getHand().stream().map(CardInstance::getId).toList();
        List<String> h2 = r2.getBattle().getHand().stream().map(CardInstance::getId).toList();
        assertEquals(h1, h2);
    }
}
