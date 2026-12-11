import type { BattleState, CardDef, CardInstance, RunState } from '../types/game';

export interface HeatZoneInfo {
  id: 'normal' | 'safe_boost' | 'overheat' | 'critical';
  label: string;
  boilerDamage: number;
  boosted: boolean;
}

export interface DamagePreview {
  total: number;
  boosted: boolean;
  combo: boolean;
  exposed: boolean;
}

export interface HoverPreview {
  oldHeat: number;
  newHeat: number;
  oldZone: HeatZoneInfo;
  newZone: HeatZoneInfo;
  nextBlock: number;
  otherCardPreviews: Record<string, DamagePreview>;
}

export function getHeatZone(heat: number): HeatZoneInfo {
  if (heat >= 90) return { id: 'critical', label: '极限超压', boilerDamage: 6, boosted: true };
  if (heat >= 70) return { id: 'overheat', label: '过热增压', boilerDamage: 3, boosted: true };
  if (heat >= 60) return { id: 'safe_boost', label: '安全增压', boilerDamage: 0, boosted: true };
  return { id: 'normal', label: '常温', boilerDamage: 0, boosted: false };
}

export function isComboActive(def: CardDef, battle: BattleState): boolean {
  if (def.combo === 'prev_heat_up') return battle.lastCardRaisedHeat;
  if (def.combo === 'block_at_least_6') return battle.block >= 6;
  if (def.combo === 'heat_at_least_90') return battle.heat >= 90;
  return false;
}

export function computeCardDamage(
  inst: CardInstance,
  cardMap: Record<string, CardDef>,
  battle: BattleState
): DamagePreview {
  const def = cardMap[inst.id];
  if (!def || def.damage <= 0) {
    return { total: 0, boosted: false, combo: false, exposed: false };
  }
  let base = def.damage + (inst.upgraded ? 2 : 0);
  const boosted = def.boostable && battle.heat >= 60;
  if (boosted) base = Math.round(base * 1.5);
  const combo = isComboActive(def, battle);
  if (combo) base += def.comboBonus || 0;
  const exposed = battle.enemy.exposed;
  if (exposed) base = Math.round(base * 1.25);
  return { total: base, boosted, combo, exposed };
}

/**
 * Pure Dry-Run simulator: computes how hovering a card changes heat, block,
 * and every OTHER card's damage/combo without mutating state or calling backend.
 */
export function previewCardHover(
  state: RunState | null,
  cardMap: Record<string, CardDef>,
  handIndex: number | null
): HoverPreview | null {
  if (!state || state.phase !== 'battle' || !state.battle || handIndex === null) return null;
  const b = state.battle;
  const inst = b.hand[handIndex];
  if (!inst) return null;
  const def = cardMap[inst.id];
  if (!def || b.energy < def.cost) return null;

  const oldHeat = b.heat;
  const newHeat = Math.max(0, Math.min(100, oldHeat + (def.heatDelta || 0)));
  const raised = newHeat > oldHeat;
  const lowered = newHeat < oldHeat;

  let nextBlock = b.block + (def.block || 0);
  if (lowered && state.moduleId === 'condenser_car' && state.moduleLevel >= 1 && !b.condenserUsedThisBattle) {
    nextBlock += state.moduleLevel >= 2 ? 6 : 4;
  }

  const simBattle: BattleState = {
    ...b,
    heat: newHeat,
    block: nextBlock,
    lastCardRaisedHeat: raised,
  };

  const otherCardPreviews: Record<string, DamagePreview> = {};
  b.hand.forEach((c, idx) => {
    if (idx === handIndex) return;
    otherCardPreviews[c.uid] = computeCardDamage(c, cardMap, simBattle);
  });

  return {
    oldHeat,
    newHeat,
    oldZone: getHeatZone(oldHeat),
    newZone: getHeatZone(newHeat),
    nextBlock,
    otherCardPreviews,
  };
}
