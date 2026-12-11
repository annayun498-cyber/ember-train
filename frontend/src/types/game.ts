export interface ModuleDef {
  id: string;
  name: string;
  tag: string;
  unlockCost: number;
  upgradeCost: number;
  lv1Desc: string;
  lv2Desc: string;
}

export interface CardDef {
  id: string;
  name: string;
  category: 'weapon' | 'defense' | 'boiler';
  categoryLabel: string;
  highTier?: boolean;
  cost: number;
  damage: number;
  boostable: boolean;
  block: number;
  heatDelta: number;
  combo?: string;
  comboBonus?: number;
  energyGain?: number;
  exhaust?: boolean;
  drawIfOverheat?: number;
  shredArmor?: number;
  art: string;
  tempTint?: string;
  desc: string;
}

export interface IntentDef {
  type: 'attack' | 'armor' | 'vent' | 'exposed_idle';
  value: number;
  label: string;
}

export interface StageDef {
  index: number;
  location: string;
  enemyName: string;
  maxHp: number;
  maxArmor: number;
  art: string;
  pattern: IntentDef[];
}

export interface GameConfig {
  configVersion: string;
  starterDeckIds: string[];
  rewardPoolIds: string[];
  modules: ModuleDef[];
  cards: CardDef[];
  stages: StageDef[];
}

export interface GarageState {
  playerId: string;
  nickname: string;
  token?: string;
  supplies: number;
  selectedModuleId: string;
  unlockedCards: string[];
  moduleLevels: Record<string, number>;
  presetDeck: string[];
  activeRunId: string | null;
  unlockedCardId?: string;
  unlockedCardName?: string;
}

export interface CardInstance {
  uid: string;
  id: string;
  upgraded: boolean;
}

export interface EnemyState {
  name: string;
  location: string;
  art: string;
  hp: number;
  maxHp: number;
  armor: number;
  maxArmor: number;
  intentIndex: number;
  exposed: boolean;
  pattern: IntentDef[];
}

export interface BattleState {
  turn: number;
  energy: number;
  maxEnergy: number;
  block: number;
  heat: number;
  condenserUsedThisBattle: boolean;
  pressurizedLv2UsedThisBattle: boolean;
  lastCardRaisedHeat: boolean;
  drawPile: CardInstance[];
  hand: CardInstance[];
  discardPile: CardInstance[];
  exhaustPile: CardInstance[];
  enemy: EnemyState;
}

export interface RunState {
  seed: number;
  moduleId: string;
  moduleLevel: number;
  phase: 'battle' | 'reward' | 'repair' | 'victory' | 'defeat';
  stageIndex: number;
  stagesWon: number;
  hp: number;
  maxHp: number;
  hasCapacitor: boolean;
  capacitorUsed: boolean;
  totalTurns: number;
  cardsPlayed: number;
  overheatTurns: number;
  suppliesEarned: number;
  deck: CardInstance[];
  rewardOptions: CardInstance[];
  pickedCards: string[];
  battle: BattleState | null;
}

export interface GameEvent {
  type: string;
  data: Record<string, any>;
}

export interface RunResponse {
  runId: string;
  status: string;
  actionSeq: number;
  state: RunState;
  events: GameEvent[];
}

export interface StatsOverview {
  totalRuns: number;
  wins: number;
  winRate: number;
  avgTurns: number;
  avgOverheatTurns: number;
  cardPickCounts: Record<string, number>;
  recentRuns: Array<{
    runId: string;
    seed: number;
    moduleId: string;
    won: boolean;
    durationSec: number;
    turns: number;
    overheatTurns: number;
    finalHp: number;
  }>;
}
