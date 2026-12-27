// Deterministic Seeded PRNG (Mulberry32)
export function createRng(seed) {
  let a = seed >>> 0;
  return function next() {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function shuffleWithRng(arr, rng) {
  const copy = [...arr];
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    [copy[i], copy[j]] = [copy[j], copy[i]];
  }
  return copy;
}

// Garage Modules (v2)
export const MODULES = {
  reinforced_hull: {
    id: "reinforced_hull",
    name: "加固车壳",
    desc: "耐久上限与出发耐久从 42 提高到 46。",
    tag: "生存",
  },
  pressurized_car: {
    id: "pressurized_car",
    name: "增压车厢",
    desc: "每场战斗开局热量从 50% 提到 60%（开局即入安全增压区）。",
    tag: "输出",
  },
  condenser_car: {
    id: "condenser_car",
    name: "冷凝车厢",
    desc: "每场首次打出实际降温的牌时，额外获得 4 点格挡。",
    tag: "控温",
  },
};

// 12 Cards (v2 Spec)
export const CARDS = {
  shovel_coal: {
    id: "shovel_coal",
    name: "铲煤",
    category: "boiler",
    categoryLabel: "锅炉",
    cost: 1,
    damage: 4,
    boostable: false,
    block: 0,
    heatDelta: 20,
    art: "./assets/cards/card-shovel-coal.jpg",
    desc: "造成 {dmg} 点伤害，热量 +20%。",
  },
  regulator: {
    id: "regulator",
    name: "稳压器",
    category: "boiler",
    categoryLabel: "锅炉",
    cost: 1,
    damage: 0,
    boostable: false,
    block: 4,
    heatDelta: 10,
    art: "./assets/cards/card-regulator.jpg",
    desc: "获得 4 点格挡，热量 +10%。从 50% 精准升至 60% 安全增压区。",
  },
  relief_valve: {
    id: "relief_valve",
    name: "泄压阀",
    category: "boiler",
    categoryLabel: "锅炉",
    cost: 1,
    damage: 0,
    boostable: false,
    block: 6,
    heatDelta: -20,
    art: "./assets/cards/card-relief-valve.jpg",
    desc: "获得 6 点格挡，热量 -20%。",
  },
  steam_cannon: {
    id: "steam_cannon",
    name: "蒸汽炮",
    category: "weapon",
    categoryLabel: "武器",
    cost: 2,
    damage: 11,
    boostable: true,
    block: 0,
    heatDelta: 0,
    combo: "prev_heat_up",
    comboBonus: 3,
    art: "./assets/cards/card-steam-cannon.jpg",
    desc: "造成 {dmg} 点伤害（增压 +50%）。本回合上一张实际升温时额外 +3 伤。",
  },
  piston_ram: {
    id: "piston_ram",
    name: "活塞撞锤",
    category: "weapon",
    categoryLabel: "武器",
    cost: 1,
    damage: 7,
    boostable: true,
    block: 0,
    heatDelta: 0,
    combo: "block_at_least_6",
    comboBonus: 3,
    art: "./assets/cards/card-piston-ram.jpg",
    desc: "造成 {dmg} 点伤害（增压 +50%）。出牌时格挡 ≥6 额外 +3 伤。",
  },
  armor_plate: {
    id: "armor_plate",
    name: "装甲板",
    category: "defense",
    categoryLabel: "防御",
    cost: 1,
    damage: 0,
    boostable: false,
    block: 7,
    heatDelta: 0,
    art: "./assets/cards/card-armor-plate.jpg",
    desc: "获得 7 点格挡。",
  },

  // Unlockable / Reward Pool (6 cards, 2 per category)
  high_heat_fuel: {
    id: "high_heat_fuel",
    name: "高热燃料",
    category: "boiler",
    categoryLabel: "锅炉",
    cost: 1,
    damage: 0,
    boostable: false,
    block: 4,
    heatDelta: 30,
    art: "./assets/cards/card-shovel-coal.jpg",
    tempTint: "saturate(1.45) hue-rotate(-10deg)",
    desc: "获得 4 点格挡，热量 +30%。迅速拉高温度准备爆发。",
  },
  overload_coil: {
    id: "overload_coil",
    name: "过载线圈",
    category: "boiler",
    categoryLabel: "锅炉",
    cost: 0,
    damage: 0,
    boostable: false,
    block: 0,
    heatDelta: 20,
    energyGain: 1,
    exhaust: true,
    art: "./assets/cards/card-overload-coil.jpg",
    desc: "热量 +20%，本回合 +1 能量。消耗（本场移出）。",
  },
  condenser_loop: {
    id: "condenser_loop",
    name: "冷凝回路",
    category: "defense",
    categoryLabel: "防御",
    cost: 2,
    damage: 0,
    boostable: false,
    block: 14,
    heatDelta: -30,
    art: "./assets/cards/card-condenser-loop.jpg",
    desc: "获得 14 点格挡，热量 -30%。可把 90% 拉回 60%。",
  },
  waste_heat_recovery: {
    id: "waste_heat_recovery",
    name: "余热回收",
    category: "defense",
    categoryLabel: "防御",
    cost: 1,
    damage: 0,
    boostable: false,
    block: 5,
    heatDelta: -10,
    drawIfOverheat: 1,
    art: "./assets/cards/card-relief-valve.jpg",
    tempTint: "hue-rotate(15deg) brightness(1.05)",
    desc: "获得 5 点格挡，热量 -10%。出牌前热量 ≥70% 时抽 1 张牌。",
  },
  armor_piercer: {
    id: "armor_piercer",
    name: "破甲冲头",
    category: "weapon",
    categoryLabel: "武器",
    cost: 2,
    damage: 9,
    boostable: true,
    block: 0,
    heatDelta: 0,
    shredArmor: 8,
    art: "./assets/cards/card-piston-ram.jpg",
    tempTint: "saturate(1.3) contrast(1.1)",
    desc: "若目标有护甲先移除至多 8 点，再造成 {dmg} 点伤害（增压 +50%）。",
  },
  overpressure_jet: {
    id: "overpressure_jet",
    name: "超压射流",
    category: "weapon",
    categoryLabel: "武器 · 高阶",
    highTier: true,
    cost: 3,
    damage: 15,
    boostable: true,
    block: 0,
    heatDelta: 0,
    combo: "heat_at_least_90",
    comboBonus: 7,
    art: "./assets/cards/card-overpressure-jet.jpg",
    desc: "造成 {dmg} 点伤害（增压 +50%）。热量 ≥90% 时额外 +7 伤。",
  },
};

export const STARTER_DECK_IDS = [
  "shovel_coal",
  "regulator",
  "relief_valve",
  "steam_cannon",
  "steam_cannon",
  "piston_ram",
  "armor_plate",
  "armor_plate",
];

export const REWARD_POOL_IDS = [
  "high_heat_fuel",
  "overload_coil",
  "condenser_loop",
  "waste_heat_recovery",
  "armor_piercer",
  "overpressure_jet",
];

// 3 Stages (v2 Spec with fixed Boss 4-step cycle)
export const STAGES = [
  {
    index: 0,
    location: "废弃换轨站",
    enemyName: "轨道维修机",
    maxHp: 26,
    maxArmor: 0,
    art: "./assets/units/enemy-repair-drone-cutout.png",
    pattern: [
      { type: "attack", value: 9, label: "攻击 9" },
      { type: "attack", value: 7, label: "攻击 7" },
    ],
  },
  {
    index: 1,
    location: "主干供热管道",
    enemyName: "巡检机",
    maxHp: 40,
    maxArmor: 8,
    art: "./assets/units/enemy-patrol-mech-cutout.png",
    pattern: [
      { type: "armor", value: 8, label: "护甲 +8" },
      { type: "attack", value: 12, label: "攻击 12" },
      { type: "attack", value: 6, label: "攻击 6" },
    ],
  },
  {
    index: 2,
    location: "供暖中枢",
    enemyName: "封锁机（Boss）",
    maxHp: 52,
    maxArmor: 10,
    art: "./assets/units/enemy-blockade-boss-cutout.png",
    pattern: [
      { type: "armor", value: 10, label: "护甲 +10" },
      { type: "attack", value: 16, label: "重击 16" },
      { type: "vent", value: 0, label: "散热（清甲→下回合暴露）" },
      { type: "exposed_idle", value: 0, label: "核心暴露（受伤 +25%）" },
    ],
  },
];
