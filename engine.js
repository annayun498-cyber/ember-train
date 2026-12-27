import { CARDS, STAGES, STARTER_DECK_IDS, REWARD_POOL_IDS, createRng, shuffleWithRng } from "./data.js";

let nextUid = 1;
export function makeCardInstance(cardId, upgraded = false) {
  return {
    uid: `c_${nextUid++}`,
    id: cardId,
    upgraded,
  };
}

export function getHeatZone(heat) {
  if (heat >= 90) return { id: "critical", label: "极限超压", boilerDamage: 6, boosted: true };
  if (heat >= 70) return { id: "overheat", label: "过热增压", boilerDamage: 3, boosted: true };
  if (heat >= 60) return { id: "safe_boost", label: "安全增压", boilerDamage: 0, boosted: true };
  return { id: "normal", label: "常温", boilerDamage: 0, boosted: false };
}

export function isComboActive(cardDef, battle) {
  if (cardDef.combo === "prev_heat_up") return battle.lastCardRaisedHeat === true;
  if (cardDef.combo === "block_at_least_6") return battle.block >= 6;
  if (cardDef.combo === "heat_at_least_90") return battle.heat >= 90;
  return false;
}

export function computeCardDamage(cardInst, battle) {
  const def = CARDS[cardInst.id];
  if (!def.damage) return { total: 0, boosted: false, combo: false, exposed: false };

  let base = def.damage + (cardInst.upgraded ? 2 : 0);
  const boosted = def.boostable && battle.heat >= 60;
  if (boosted) {
    base = Math.round(base * 1.5);
  }
  const combo = isComboActive(def, battle);
  if (combo) {
    base += def.comboBonus || 0;
  }
  const exposed = battle.enemy.exposed === true;
  if (exposed) {
    base = Math.round(base * 1.25);
  }
  return { total: base, boosted, combo, exposed };
}

export function createRun(moduleId, seed = Math.floor(Math.random() * 999999)) {
  const maxHp = moduleId === "reinforced_hull" ? 46 : 42;
  const deck = STARTER_DECK_IDS.map((id) => makeCardInstance(id, false));
  const state = {
    seed,
    rngStep: 0,
    moduleId,
    phase: "battle", // battle | reward | repair | victory | defeat
    stageIndex: 0,
    hp: maxHp,
    maxHp,
    deck,
    hasCapacitor: false,
    capacitorUsed: false,
    rewardOptions: [],
    battle: null,
    telemetry: {
      startedAt: Date.now(),
      turns: 0,
      cardsPlayed: 0,
      overheatTurns: 0,
      pickedCards: [],
    },
  };
  startStage(state, 0);
  return state;
}

function getStageRng(state, salt = 0) {
  state.rngStep += 1;
  return createRng(state.seed + state.stageIndex * 1009 + state.rngStep * 37 + salt);
}

export function startStage(state, stageIndex) {
  const cfg = STAGES[stageIndex];
  const rng = getStageRng(state, 1);
  const drawPile = shuffleWithRng(state.deck.map((c) => ({ ...c })), rng);

  state.stageIndex = stageIndex;
  state.phase = "battle";
  state.battle = {
    turn: 1,
    energy: 3,
    maxEnergy: 3,
    block: 0,
    heat: state.moduleId === "pressurized_car" ? 60 : 50,
    condenserUsedThisBattle: false,
    lastCardRaisedHeat: false,
    drawPile,
    hand: [],
    discardPile: [],
    exhaustPile: [],
    enemy: {
      name: cfg.enemyName,
      location: cfg.location,
      art: cfg.art,
      hp: cfg.maxHp,
      maxHp: cfg.maxHp,
      armor: 0,
      maxArmor: cfg.maxArmor,
      pattern: cfg.pattern,
      intentIndex: 0,
      exposed: false,
    },
  };

  drawCards(state, 5);
}

export function drawCards(state, count) {
  const b = state.battle;
  const drawn = [];
  for (let i = 0; i < count; i++) {
    if (b.drawPile.length === 0) {
      if (b.discardPile.length === 0) break;
      const rng = getStageRng(state, 7);
      b.drawPile = shuffleWithRng(b.discardPile, rng);
      b.discardPile = [];
    }
    const card = b.drawPile.pop();
    if (card) {
      b.hand.push(card);
      drawn.push(card);
    }
  }
  return drawn;
}

export function getCurrentIntent(enemy) {
  return enemy.pattern[enemy.intentIndex % enemy.pattern.length];
}

// Dry-run What-if simulation when hovering a card in hand (does NOT mutate real state)
export function previewCardHover(state, handIndex) {
  if (!state || state.phase !== "battle") return null;
  const b = state.battle;
  const cardInst = b.hand[handIndex];
  if (!cardInst) return null;
  const def = CARDS[cardInst.id];
  if (b.energy < def.cost) return null;

  const oldHeat = b.heat;
  const newHeat = Math.max(0, Math.min(100, oldHeat + (def.heatDelta || 0)));
  const actuallyRaised = newHeat > oldHeat;
  const actuallyLowered = newHeat < oldHeat;

  let nextBlock = b.block + (def.block || 0);
  if (actuallyLowered && state.moduleId === "condenser_car" && !b.condenserUsedThisBattle) {
    nextBlock += 4;
  }

  const simBattle = {
    ...b,
    heat: newHeat,
    block: nextBlock,
    lastCardRaisedHeat: actuallyRaised,
  };

  // Compute how every OTHER card in hand would look after playing this card
  const otherCardPreviews = {};
  b.hand.forEach((c, idx) => {
    if (idx === handIndex) return;
    otherCardPreviews[c.uid] = computeCardDamage(c, simBattle);
  });

  return {
    oldHeat,
    newHeat,
    oldZone: getHeatZone(oldHeat),
    newZone: getHeatZone(newHeat),
    nextBlock,
    nextEnergy: b.energy - def.cost + (def.energyGain || 0),
    otherCardPreviews,
  };
}

export function playCard(state, handIndex) {
  const events = [];
  if (state.phase !== "battle") return events;
  const b = state.battle;
  const cardInst = b.hand[handIndex];
  if (!cardInst) return events;
  const def = CARDS[cardInst.id];
  if (b.energy < def.cost) return events;

  // Spend energy & remove from hand
  b.energy -= def.cost;
  b.hand.splice(handIndex, 1);
  state.telemetry.cardsPlayed += 1;
  events.push({ type: "CARD_PLAYED", cardId: def.id, name: def.name, category: def.category });

  const heatBefore = b.heat;

  // 1. Armor shred before damage (Armor Piercer)
  if (def.shredArmor && b.enemy.armor > 0) {
    const shred = Math.min(b.enemy.armor, def.shredArmor);
    b.enemy.armor -= shred;
    events.push({ type: "ARMOR_SHRED", amount: shred });
  }

  // 2. Damage settled BEFORE heat change
  if (def.damage > 0) {
    const dmgInfo = computeCardDamage(cardInst, b);
    let remaining = dmgInfo.total;
    if (b.enemy.armor > 0) {
      const absorbed = Math.min(b.enemy.armor, remaining);
      b.enemy.armor -= absorbed;
      remaining -= absorbed;
      events.push({ type: "ENEMY_ARMOR_HIT", amount: absorbed });
    }
    if (remaining > 0) {
      b.enemy.hp = Math.max(0, b.enemy.hp - remaining);
      events.push({
        type: "ENEMY_DAMAGED",
        amount: remaining,
        boosted: dmgInfo.boosted,
        combo: dmgInfo.combo,
        exposed: dmgInfo.exposed,
      });
    }
  }

  // 3. Block
  if (def.block > 0) {
    b.block += def.block;
    events.push({ type: "PLAYER_BLOCK", amount: def.block });
  }

  // 4. Heat change AFTER damage/block
  const newHeat = Math.max(0, Math.min(100, heatBefore + (def.heatDelta || 0)));
  const raised = newHeat > heatBefore;
  const lowered = newHeat < heatBefore;
  b.heat = newHeat;
  b.lastCardRaisedHeat = raised;

  if (newHeat !== heatBefore) {
    events.push({ type: "HEAT_CHANGED", from: heatBefore, to: newHeat });
  }

  // Condenser Car module bonus on first actual heat drop
  if (lowered && state.moduleId === "condenser_car" && !b.condenserUsedThisBattle) {
    b.condenserUsedThisBattle = true;
    b.block += 4;
    events.push({ type: "PLAYER_BLOCK", amount: 4, source: "冷凝车厢" });
  }

  // 5. Extra energy (Overload Coil)
  if (def.energyGain) {
    b.energy += def.energyGain;
    events.push({ type: "ENERGY_GAIN", amount: def.energyGain });
  }

  // 6. Conditional draw (Waste Heat Recovery)
  if (def.drawIfOverheat && heatBefore >= 70) {
    drawCards(state, def.drawIfOverheat);
    events.push({ type: "DRAW", count: def.drawIfOverheat });
  }

  // Move played card to discard or exhaust
  if (def.exhaust) {
    b.exhaustPile.push(cardInst);
  } else {
    b.discardPile.push(cardInst);
  }

  // Check enemy defeat immediately (avoids enemy attack & boiler damage)
  if (b.enemy.hp <= 0) {
    events.push({ type: "ENEMY_DEFEATED" });
    handleBattleWon(state);
  }

  return events;
}

export function useCapacitor(state) {
  if (state.phase !== "battle" || state.stageIndex !== 2) return [];
  if (!state.hasCapacitor || state.capacitorUsed) return [];
  state.capacitorUsed = true;
  state.battle.energy += 1;
  return [{ type: "CAPACITOR_USED", amount: 1 }];
}

export function endTurn(state) {
  const events = [];
  if (state.phase !== "battle") return events;
  const b = state.battle;
  state.telemetry.turns += 1;

  // Discard remaining hand
  while (b.hand.length > 0) {
    b.discardPile.push(b.hand.pop());
  }

  // 1. Enemy executes displayed intent
  const intent = getCurrentIntent(b.enemy);
  if (intent.type === "attack") {
    let incoming = intent.value;
    const blocked = Math.min(b.block, incoming);
    b.block -= blocked;
    incoming -= blocked;
    if (blocked > 0) events.push({ type: "ATTACK_BLOCKED", amount: blocked });
    if (incoming > 0) {
      state.hp = Math.max(0, state.hp - incoming);
      events.push({ type: "PLAYER_DAMAGED", amount: incoming, source: b.enemy.name });
    }
  } else if (intent.type === "armor") {
    const gain = Math.min(b.enemy.maxArmor - b.enemy.armor, intent.value);
    if (gain > 0) {
      b.enemy.armor += gain;
      events.push({ type: "ENEMY_ARMOR_GAIN", amount: gain });
    }
  } else if (intent.type === "vent") {
    b.enemy.armor = 0;
    b.enemy.exposed = true;
    events.push({ type: "BOSS_VENT" });
  } else if (intent.type === "exposed_idle") {
    // Exposed window ends at the end of this turn
    b.enemy.exposed = false;
    events.push({ type: "BOSS_RECOVER" });
  }

  // Advance enemy intent
  b.enemy.intentIndex = (b.enemy.intentIndex + 1) % b.enemy.pattern.length;

  // 2. Boiler damage (ignores block)
  const zone = getHeatZone(b.heat);
  if (zone.boilerDamage > 0 && state.hp > 0) {
    state.telemetry.overheatTurns += 1;
    state.hp = Math.max(0, state.hp - zone.boilerDamage);
    events.push({ type: "BOILER_DAMAGE", amount: zone.boilerDamage });
  }

  if (state.hp <= 0) {
    state.phase = "defeat";
    events.push({ type: "DEFEAT" });
    return events;
  }

  // 3. Start next player turn
  b.turn += 1;
  b.block = 0;
  b.energy = b.maxEnergy;
  b.lastCardRaisedHeat = false;
  drawCards(state, 5);
  events.push({ type: "TURN_START", turn: b.turn });
  return events;
}

function handleBattleWon(state) {
  if (state.stageIndex === 2) {
    state.phase = "victory";
    return;
  }
  // Generate 3 distinct reward cards
  const rng = getStageRng(state, 99);
  const shuffled = shuffleWithRng(REWARD_POOL_IDS, rng);

  if (state.stageIndex === 1) {
    // Stage 2 guarantees 1 upgraded weapon + 2 normal cards
    const weapons = shuffled.filter((id) => CARDS[id].category === "weapon");
    const chosenWeapon = weapons[0];
    const others = shuffled.filter((id) => id !== chosenWeapon).slice(0, 2);
    state.rewardOptions = [
      makeCardInstance(chosenWeapon, true),
      makeCardInstance(others[0], false),
      makeCardInstance(others[1], false),
    ];
  } else {
    state.rewardOptions = shuffled.slice(0, 3).map((id) => makeCardInstance(id, false));
  }
  state.phase = "reward";
}

export function pickReward(state, optionIndex) {
  if (state.phase !== "reward") return;
  if (optionIndex >= 0 && state.rewardOptions[optionIndex]) {
    const picked = state.rewardOptions[optionIndex];
    state.deck.push(picked);
    state.telemetry.pickedCards.push(CARDS[picked.id].name + (picked.upgraded ? "+" : ""));
  }
  state.rewardOptions = [];

  if (state.stageIndex === 0) {
    startStage(state, 1);
  } else if (state.stageIndex === 1) {
    state.phase = "repair";
  }
}

export function chooseRepair(state, choice, upgradeUid = null) {
  if (state.phase !== "repair") return;
  if (choice === "heal") {
    state.hp = Math.min(state.maxHp, state.hp + 8);
  } else if (choice === "upgrade" && upgradeUid) {
    const target = state.deck.find((c) => c.uid === upgradeUid && !c.upgraded && CARDS[c.id].damage > 0);
    if (target) target.upgraded = true;
  } else if (choice === "capacitor") {
    state.hasCapacitor = true;
  }
  startStage(state, 2);
}
