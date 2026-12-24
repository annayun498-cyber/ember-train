import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { computeCardDamage, getHeatZone } from '../src/engine/preview.ts';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, '..', '..');

const gameConfig = JSON.parse(
  fs.readFileSync(path.join(repoRoot, 'backend', 'src', 'main', 'resources', 'game-config.json'), 'utf8')
);
const golden = JSON.parse(
  fs.readFileSync(path.join(repoRoot, 'shared-contracts', 'golden-combat-cases.json'), 'utf8')
);

const cardMap = Object.fromEntries(gameConfig.cards.map((c) => [c.id, c]));

test('Frontend preview.ts matches all shared golden combat cases', () => {
  assert.ok(Array.isArray(golden.cases) && golden.cases.length >= 20);

  for (const c of golden.cases) {
    const battle = {
      turn: 1,
      energy: 3,
      maxEnergy: 3,
      block: c.block,
      heat: c.heat,
      lastCardRaisedHeat: c.lastCardRaisedHeat,
      condenserUsedThisBattle: false,
      pressurizedLv2UsedThisBattle: false,
      drawPile: [],
      hand: [],
      discardPile: [],
      exhaustPile: [],
      enemy: {
        name: 'ContractDummy',
        location: 'Test',
        art: '',
        hp: 50,
        maxHp: 50,
        armor: 0,
        maxArmor: 0,
        intentIndex: 0,
        exposed: c.enemyExposed,
        pattern: [],
      },
    };

    const inst = { uid: `golden_${c.name}`, id: c.cardId, upgraded: c.upgraded };
    const actual = computeCardDamage(inst, cardMap, battle);
    const actualBoilerDmg = getHeatZone(c.heat).boilerDamage;

    assert.equal(actual.total, c.expected.total, `${c.name}: total mismatch`);
    assert.equal(actual.boosted, c.expected.boosted, `${c.name}: boosted mismatch`);
    assert.equal(actual.combo, c.expected.combo, `${c.name}: combo mismatch`);
    assert.equal(actual.exposed, c.expected.exposed, `${c.name}: exposed mismatch`);
    assert.equal(actualBoilerDmg, c.expected.boilerDamage, `${c.name}: boilerDamage mismatch`);
  }
});
