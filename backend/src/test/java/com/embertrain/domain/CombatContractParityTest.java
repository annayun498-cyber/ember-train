package com.embertrain.domain;

import com.embertrain.config.GameConfig;
import com.embertrain.config.GameConfigLoader;
import com.embertrain.domain.RunModels.BattleState;
import com.embertrain.domain.RunModels.CardInstance;
import com.embertrain.domain.RunModels.DamageResult;
import com.embertrain.domain.RunModels.EnemyState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cross-language contract parity test: verifies Java CombatEngine against the exact same
 * golden-combat-cases.json fixture verified by frontend TypeScript preview.ts.
 */
class CombatContractParityTest {

    private static GameConfig config;
    private static CombatEngine engine;
    private static JsonNode casesNode;

    @BeforeAll
    static void setup() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        config = new GameConfigLoader(mapper).getConfig();
        engine = new CombatEngine();

        Path contractPath = Path.of("..", "shared-contracts", "golden-combat-cases.json").normalize();
        if (!Files.exists(contractPath)) {
            contractPath = Path.of("shared-contracts", "golden-combat-cases.json").normalize();
        }
        assertTrue(Files.exists(contractPath), "Missing shared contract file: " + contractPath.toAbsolutePath());
        casesNode = mapper.readTree(contractPath.toFile()).get("cases");
    }

    @Test
    void testAllGoldenCombatCasesMatchBackendEngine() {
        assertTrue(casesNode.isArray() && casesNode.size() >= 20, "Expected at least 20 golden parity cases");
        for (JsonNode c : casesNode) {
            String name = c.get("name").asText();
            BattleState battle = new BattleState();
            battle.setHeat(c.get("heat").asInt());
            battle.setBlock(c.get("block").asInt());
            battle.setLastCardRaisedHeat(c.get("lastCardRaisedHeat").asBoolean());

            EnemyState enemy = new EnemyState();
            enemy.setExposed(c.get("enemyExposed").asBoolean());
            battle.setEnemy(enemy);

            CardInstance inst = new CardInstance("golden_" + name, c.get("cardId").asText(), c.get("upgraded").asBoolean());
            DamageResult actual = engine.computeCardDamage(inst, config, battle);
            int actualBoilerDmg = engine.getBoilerDamage(battle.getHeat());

            JsonNode exp = c.get("expected");
            assertEquals(exp.get("total").asInt(), actual.total(), name + ": total mismatch");
            assertEquals(exp.get("boosted").asBoolean(), actual.boosted(), name + ": boosted mismatch");
            assertEquals(exp.get("combo").asBoolean(), actual.combo(), name + ": combo mismatch");
            assertEquals(exp.get("exposed").asBoolean(), actual.exposed(), name + ": exposed mismatch");
            assertEquals(exp.get("boilerDamage").asInt(), actualBoilerDmg, name + ": boilerDamage mismatch");
        }
    }
}
