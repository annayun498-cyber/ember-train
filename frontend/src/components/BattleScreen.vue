<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted } from 'vue';
import { useGameStore } from '../stores/gameStore';
import { computeCardDamage, getHeatZone, isComboActive, previewCardHover } from '../engine/preview';

const store = useGameStore();
const hoveredIdx = ref<number | null>(null);
const battleLog = ref('悬停手牌可实时预览热量与连携伤害变化');
const upgradeMode = ref(false);

const emit = defineEmits<{
  (e: 'fx-events', events: any[]): void;
}>();

const run = computed(() => store.activeRun?.state || null);
const battle = computed(() => run.value?.battle || null);
const hoverPreview = computed(() => previewCardHover(run.value, store.cardMap, hoveredIdx.value));

const curZone = computed(() => getHeatZone(battle.value?.heat ?? 50));
const curIntent = computed(() => {
  const e = battle.value?.enemy;
  if (!e || !e.pattern.length) return null;
  return e.pattern[e.intentIndex % e.pattern.length];
});

const upgradableCards = computed(() =>
  (run.value?.deck || []).filter((c) => !c.upgraded && (store.cardMap[c.id]?.damage || 0) > 0)
);

watch(
  () => store.eventTick,
  () => {
    if (!store.lastEvents.length) return;
    emit('fx-events', store.lastEvents);
    for (const ev of store.lastEvents) {
      if (ev.type === 'CARD_PLAYED') battleLog.value = `打出「${ev.data.name}」`;
      else if (ev.type === 'BOILER_DAMAGE') battleLog.value = `锅炉过热！承受 ${ev.data.amount} 点炉损`;
      else if (ev.type === 'BOSS_VENT') battleLog.value = '封锁机散热清甲！下回合核心暴露（受伤 +25%）';
      else if (ev.type === 'ENEMY_DEFEATED') battleLog.value = '目标击毁！';
    }
  }
);

function cardDescHtml(inst: any) {
  const def = store.cardMap[inst.id];
  if (!def || !battle.value) return '';
  if (!def.damage) return def.desc;
  const cur = computeCardDamage(inst, store.cardMap, battle.value);
  const sim = hoverPreview.value?.otherCardPreviews[inst.uid];
  if (sim && sim.total !== cur.total) {
    const cls = sim.total > cur.total ? 'max' : '';
    return def.desc.replace('{dmg}', `<span class="dmg-hl ${cls}">${cur.total}→${sim.total}</span>`);
  }
  const cls = cur.combo || cur.exposed ? 'max' : cur.boosted ? 'boost' : '';
  return def.desc.replace('{dmg}', `<span class="dmg-hl ${cls}">${cur.total}</span>`);
}

function playCard(idx: number) {
  if (store.busy || !battle.value) return;
  const inst = battle.value.hand[idx];
  if (!inst) return;
  const def = store.cardMap[inst.id];
  if (!def || battle.value.energy < def.cost) return;
  hoveredIdx.value = null;
  store.dispatchAction({ type: 'PLAY_CARD', handIndex: idx });
}

function endTurn() {
  if (store.busy) return;
  hoveredIdx.value = null;
  store.dispatchAction({ type: 'END_TURN' });
}

function useCapacitor() {
  if (store.busy) return;
  store.dispatchAction({ type: 'USE_CAPACITOR' });
}

function pickReward(optionIndex: number) {
  store.dispatchAction({ type: 'PICK_REWARD', optionIndex });
}

function chooseRepair(choice: string, upgradeUid?: string) {
  upgradeMode.value = false;
  store.dispatchAction({ type: 'CHOOSE_REPAIR', choice, upgradeUid });
}

function onKeyDown(e: KeyboardEvent) {
  if (!run.value || run.value.phase !== 'battle' || store.busy) return;
  if (e.key >= '1' && e.key <= '9') {
    const idx = Number(e.key) - 1;
    if (idx < (battle.value?.hand.length || 0)) playCard(idx);
  } else if (e.key === 'e' || e.key === 'E') {
    endTurn();
  } else if (e.key === 'c' || e.key === 'C') {
    if (run.value.stageIndex === 2 && run.value.hasCapacitor && !run.value.capacitorUsed) {
      useCapacitor();
    }
  }
}

onMounted(() => window.addEventListener('keydown', onKeyDown));
onUnmounted(() => window.removeEventListener('keydown', onKeyDown));
</script>

<template>
  <div v-if="run && battle" class="battle-hud">
    <!-- Top HUD -->
    <div class="top-hud">
      <div class="hud-box">
        <div class="stage-pill">
          <strong>{{ run.stageIndex + 1 }}/3 {{ battle.enemy.location }}</strong>
          <div class="dots">
            <span v-for="i in 3" :key="i" class="dot" :class="{ done: i - 1 < run.stageIndex, now: i - 1 === run.stageIndex }" />
          </div>
        </div>
        <div class="hp-row">
          <span class="lbl">车体</span>
          <div class="bar-bg">
            <div class="bar-hp" :style="{ width: `${Math.max(0, (run.hp / run.maxHp) * 100)}%` }" />
            <span class="bar-txt">{{ run.hp }} / {{ run.maxHp }}</span>
          </div>
          <span class="block-pill">
            格挡 {{ hoverPreview && hoverPreview.nextBlock !== battle.block ? `${battle.block} → ${hoverPreview.nextBlock}` : battle.block }}
          </span>
        </div>
      </div>

      <!-- Heat Gauge -->
      <div class="hud-box">
        <div class="heat-head">
          <span>
            锅炉热量：<strong>{{ hoverPreview && hoverPreview.newHeat !== battle.heat ? hoverPreview.newZone.label : curZone.label }}</strong>
          </span>
          <span class="heat-num" :style="{ color: battle.heat >= 90 ? '#ff4d4f' : battle.heat >= 70 ? '#ff7b33' : battle.heat >= 60 ? '#ffbe55' : 'var(--frost)' }">
            {{ hoverPreview && hoverPreview.newHeat !== battle.heat ? `${battle.heat}% → ${hoverPreview.newHeat}%` : `${battle.heat}%` }}
          </span>
        </div>
        <div class="heat-track">
          <div class="heat-marker" :style="{ left: `calc(${battle.heat}% - 2px)` }" />
          <div
            v-if="hoverPreview && hoverPreview.newHeat !== battle.heat"
            class="heat-preview"
            :style="{ left: `calc(${hoverPreview.newHeat}% - 2px)` }"
          />
        </div>
        <div class="ticks">
          <span>0% 常温</span>
          <span style="color: #ffbe55">60% 安全增压</span>
          <span style="color: #ff7b33">70% -3炉损</span>
          <span style="color: #ff4d4f">90% -6/爆发</span>
        </div>
      </div>

      <!-- Right Info -->
      <div class="hud-box right-box">
        <div class="meta-row">
          <span>第 {{ battle.turn }} 回合 · Seed {{ run.seed }}</span>
          <button class="btn-ghost" style="padding: 3px 9px; font-size: 11px" @click="store.screen = 'garage'">返回车库</button>
        </div>
        <div class="log-line">{{ battleLog }}</div>
      </div>
    </div>

    <!-- Enemy Floating Status (top-right arena) -->
    <div class="enemy-hud-wrap">
      <div class="enemy-hud">
        <div class="intent-row">
          <strong>{{ battle.enemy.name }}</strong>
          <span
            v-if="curIntent"
            class="intent-tag"
            :class="curIntent.type === 'attack' ? 'atk' : curIntent.type === 'armor' ? 'arm' : 'exp'"
          >
            {{ curIntent.label }}
          </span>
        </div>
        <div class="hp-row">
          <div class="bar-bg">
            <div class="bar-enemy" :style="{ width: `${Math.max(0, (battle.enemy.hp / battle.enemy.maxHp) * 100)}%` }" />
            <span class="bar-txt">{{ battle.enemy.hp }} / {{ battle.enemy.maxHp }}</span>
          </div>
          <span v-if="battle.enemy.armor > 0" class="block-pill">护甲 {{ battle.enemy.armor }}</span>
        </div>
      </div>
    </div>

    <!-- Bottom Hand & Controls -->
    <div class="bottom-bar">
      <div class="side">
        <div class="orb">
          <span class="val">{{ battle.energy }}/{{ battle.maxEnergy }}</span>
          <span class="lbl">能量</span>
        </div>
        <div class="piles">抽牌: {{ battle.drawPile.length }} · 弃牌: {{ battle.discardPile.length }}</div>
      </div>

      <div class="hand">
        <div
          v-for="(inst, idx) in battle.hand"
          :key="inst.uid"
          class="card"
          :class="{
            disabled: battle.energy < (store.cardMap[inst.id]?.cost ?? 99) || store.busy || run.phase !== 'battle',
            'combo-lit': battle.energy >= (store.cardMap[inst.id]?.cost ?? 99) && isComboActive(store.cardMap[inst.id], battle),
            'preview-boosted':
              hoverPreview?.otherCardPreviews[inst.uid] &&
              hoverPreview.otherCardPreviews[inst.uid].total > computeCardDamage(inst, store.cardMap, battle).total,
          }"
          @mouseenter="hoveredIdx = idx"
          @mouseleave="hoveredIdx = null"
          @click="playCard(idx)"
        >
          <span class="key">{{ idx + 1 }}</span>
          <div class="c-head">
            <span class="c-cost">{{ store.cardMap[inst.id]?.cost }}</span>
            <span class="c-name" :class="{ up: inst.upgraded }">{{ store.cardMap[inst.id]?.name }}{{ inst.upgraded ? '+' : '' }}</span>
          </div>
          <div class="c-art">
            <img
              :src="store.cardMap[inst.id]?.art"
              :alt="store.cardMap[inst.id]?.name"
              :style="store.cardMap[inst.id]?.tempTint ? { filter: store.cardMap[inst.id].tempTint } : {}"
            />
            <span class="c-cat">{{ store.cardMap[inst.id]?.categoryLabel }}</span>
          </div>
          <div class="c-body" v-html="cardDescHtml(inst)" />
        </div>
      </div>

      <div class="side" style="align-items: flex-end">
        <button
          v-if="run.stageIndex === 2 && run.hasCapacitor && !run.capacitorUsed"
          class="btn-ghost"
          style="width: 100%; border-color: #ffbe55; color: #ffbe55"
          :disabled="store.busy"
          @click="useCapacitor"
        >
          ⚡ 应急电容 [C]
        </button>
        <button class="btn-primary" style="width: 100%" :disabled="store.busy || run.phase !== 'battle'" @click="endTurn">
          结束回合 [E]
        </button>
      </div>
    </div>

    <!-- Reward Modal -->
    <div v-if="run.phase === 'reward'" class="modal-backdrop">
      <div class="modal-box">
        <h2>{{ run.stageIndex === 1 ? '第 2 场胜利 · 含升级武器三选一' : '第 1 场胜利 · 战利品三选一' }}</h2>
        <p class="sub">选择一张加入本局牌组，或跳过以保持牌库精简</p>
        <div class="choice-row">
          <div v-for="(inst, idx) in run.rewardOptions" :key="inst.uid" class="card" @click="pickReward(idx)">
            <div class="c-head">
              <span class="c-cost">{{ store.cardMap[inst.id]?.cost }}</span>
              <span class="c-name" :class="{ up: inst.upgraded }">{{ store.cardMap[inst.id]?.name }}{{ inst.upgraded ? '+' : '' }}</span>
            </div>
            <div class="c-art">
              <img :src="store.cardMap[inst.id]?.art" :alt="store.cardMap[inst.id]?.name" />
              <span class="c-cat">{{ store.cardMap[inst.id]?.categoryLabel }}</span>
            </div>
            <div class="c-body">
              {{ store.cardMap[inst.id]?.desc.replace('{dmg}', String((store.cardMap[inst.id]?.damage || 0) + (inst.upgraded ? 2 : 0))) }}
            </div>
          </div>
        </div>
        <button class="btn-ghost" @click="pickReward(-1)">跳过选牌 →</button>
      </div>
    </div>

    <!-- Repair Modal -->
    <div v-if="run.phase === 'repair'" class="modal-backdrop">
      <div class="modal-box">
        <h2>地下维修站 · 最终战前整备</h2>
        <p class="sub">即将进入供暖中枢迎战 Boss「封锁机」</p>
        <div v-if="!upgradeMode" class="choice-row">
          <div class="repair-card" @click="chooseRepair('heal')">
            <h3>🔧 抢修车体</h3>
            <p>恢复 8 点耐久（当前 {{ run.hp }}/{{ run.maxHp }}）。</p>
          </div>
          <div class="repair-card" @click="upgradableCards.length && (upgradeMode = true)">
            <h3>🔥 武器强化</h3>
            <p>升级一张现有攻击牌，基础伤害 +2。</p>
          </div>
          <div class="repair-card" @click="chooseRepair('capacitor')">
            <h3>⚡ 应急电容</h3>
            <p>最终战任一回合免费 +1 能量，限用一次。</p>
          </div>
        </div>
        <div v-else>
          <div class="choice-row">
            <div v-for="inst in upgradableCards" :key="inst.uid" class="card" @click="chooseRepair('upgrade', inst.uid)">
              <div class="c-head">
                <span class="c-cost">{{ store.cardMap[inst.id]?.cost }}</span>
                <span class="c-name up">{{ store.cardMap[inst.id]?.name }}+</span>
              </div>
              <div class="c-art"><img :src="store.cardMap[inst.id]?.art" /></div>
              <div class="c-body">
                基础伤害 {{ store.cardMap[inst.id]?.damage }} → <strong style="color: #72f295">{{ (store.cardMap[inst.id]?.damage || 0) + 2 }}</strong>
              </div>
            </div>
          </div>
          <button class="btn-ghost" @click="upgradeMode = false">返回三选一</button>
        </div>
      </div>
    </div>

    <!-- Victory / Defeat Modal -->
    <div v-if="run.phase === 'victory' || run.phase === 'defeat'" class="modal-backdrop">
      <div class="modal-box">
        <h2>{{ run.phase === 'victory' ? '🔥 供暖重启 · 通关成功！' : '❄️ 车体损毁 · 行程终止' }}</h2>
        <p class="sub">
          后端已自动结算本局收益：<strong>+{{ run.suppliesEarned }} 份物资</strong>（Seed: {{ run.seed }}）
        </p>
        <div class="tel-grid">
          <div class="tile"><div class="num">{{ run.totalTurns }}</div><div class="lbl">总回合</div></div>
          <div class="tile"><div class="num">{{ run.overheatTurns }}</div><div class="lbl">过热回合</div></div>
          <div class="tile"><div class="num">{{ run.hp }}/{{ run.maxHp }}</div><div class="lbl">剩余耐久</div></div>
          <div class="tile"><div class="num">+{{ run.suppliesEarned }}</div><div class="lbl">获得物资</div></div>
        </div>
        <div style="display: flex; justify-content: center; gap: 12px">
          <button class="btn-ghost" @click="store.startRun(run.seed)">同种子再打一局</button>
          <button class="btn-primary" @click="store.screen = 'garage'">返回车库消费物资</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.battle-hud {
  position: absolute;
  inset: 0;
  z-index: 12;
  pointer-events: none;
}
.top-hud {
  position: absolute;
  top: 12px;
  left: 16px;
  right: 16px;
  display: grid;
  grid-template-columns: 1fr 370px 1fr;
  gap: 12px;
  align-items: start;
}
.hud-box {
  pointer-events: auto;
  background: var(--panel-bg);
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 10px 14px;
  backdrop-filter: blur(8px);
}
.stage-pill,
.heat-head,
.meta-row,
.intent-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  margin-bottom: 6px;
}
.dots { display: flex; gap: 6px; }
.dot { width: 10px; height: 10px; border-radius: 50%; background: #2b3644; border: 1px solid #4e6076; }
.dot.done { background: #52c41a; }
.dot.now { background: var(--ember); box-shadow: 0 0 8px var(--ember); }
.hp-row { display: flex; align-items: center; gap: 10px; font-size: 12px; }
.lbl { color: var(--dim); }
.bar-bg { flex: 1; height: 15px; background: #1a212b; border-radius: 4px; overflow: hidden; position: relative; }
.bar-hp { height: 100%; background: linear-gradient(90deg, #2b8a3e, #51cf66); transition: width 0.25s; }
.bar-enemy { height: 100%; background: linear-gradient(90deg, #b82925, #ef4e2f); transition: width 0.25s; }
.bar-txt { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; text-shadow: 0 1px 2px #000; }
.block-pill { padding: 2px 9px; border-radius: 999px; font-size: 11px; font-weight: 700; background: rgba(124, 196, 232, 0.2); border: 1px solid rgba(124, 196, 232, 0.5); color: var(--frost); }
.heat-track {
  position: relative; height: 16px; border-radius: 5px;
  background: linear-gradient(90deg, #223548 0%, #2b4e6e 59%, #b8821d 60%, #e09f24 69%, #d9581e 70%, #e84418 89%, #cc1818 90%, #ff2a1f 100%);
  border: 1px solid rgba(255, 255, 255, 0.16);
}
.heat-marker { position: absolute; top: -3px; bottom: -3px; width: 4px; background: #fff; border-radius: 2px; box-shadow: 0 0 10px #fff; transition: left 0.2s; }
.heat-preview { position: absolute; top: -4px; bottom: -4px; width: 4px; background: #ffbe55; border-radius: 2px; box-shadow: 0 0 12px #ffbe55; }
.ticks { display: flex; justify-content: space-between; font-size: 10px; color: var(--dim); margin-top: 4px; }
.right-box { justify-self: end; min-width: 240px; }
.log-line { font-size: 12px; color: #c8d7e6; }

.enemy-hud-wrap { position: absolute; right: 5%; top: 102px; pointer-events: auto; }
.enemy-hud { width: 260px; background: var(--panel-bg); border: 1px solid var(--border); border-radius: 8px; padding: 8px 12px; backdrop-filter: blur(6px); }
.intent-tag { padding: 2px 8px; border-radius: 999px; font-size: 11px; font-weight: 700; }
.intent-tag.atk { background: rgba(255, 59, 48, 0.22); color: #ff8a80; border: 1px solid rgba(255, 59, 48, 0.55); }
.intent-tag.arm { background: rgba(124, 196, 232, 0.2); color: var(--frost); border: 1px solid rgba(124, 196, 232, 0.45); }
.intent-tag.exp { background: rgba(255, 149, 0, 0.25); color: #ffd180; border: 1px solid rgba(255, 149, 0, 0.65); }

.bottom-bar {
  position: absolute; left: 0; right: 0; bottom: 0; height: 262px;
  display: flex; align-items: flex-end; justify-content: space-between;
  padding: 0 20px 14px;
  background: linear-gradient(to top, rgba(6, 9, 14, 0.94) 55%, transparent 100%);
}
.side { pointer-events: auto; display: flex; flex-direction: column; gap: 8px; width: 148px; }
.orb {
  width: 66px; height: 66px; border-radius: 50%;
  background: radial-gradient(circle at 35% 30%, #ffe08a, #ff6b2b 62%, #7d1d06);
  border: 2px solid rgba(255, 224, 140, 0.7);
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  color: #160904; font-weight: 900;
}
.orb .val { font-size: 22px; line-height: 1; }
.orb .lbl { font-size: 10px; color: #160904; }
.piles { font-size: 12px; color: var(--dim); background: rgba(16, 22, 32, 0.86); border: 1px solid var(--border); border-radius: 6px; padding: 6px 10px; }
.hand { pointer-events: auto; display: flex; align-items: flex-end; justify-content: center; gap: 10px; flex: 1; }

.card {
  position: relative; width: 166px; border-radius: 10px;
  background: linear-gradient(165deg, #232b36 0%, #131820 62%, #1d1512 100%);
  border: 2px solid #4c5b6e; padding: 8px; cursor: pointer;
  transition: transform 0.16s, border-color 0.16s, box-shadow 0.16s;
  box-shadow: 0 12px 26px rgba(0, 0, 0, 0.72);
}
.card:hover:not(.disabled) { transform: translateY(-20px) scale(1.06); border-color: var(--ember-gold); z-index: 5; }
.card.disabled { opacity: 0.45; cursor: not-allowed; filter: grayscale(0.45); }
.card.combo-lit { border-color: #ffbe55; box-shadow: 0 0 18px rgba(255, 190, 85, 0.45); }
.card.preview-boosted { border-color: #ff7b33; transform: translateY(-8px); box-shadow: 0 0 20px rgba(255, 107, 43, 0.65); }
.key { position: absolute; top: -9px; right: 6px; font-size: 10px; font-family: Consolas, monospace; background: #101620; color: var(--dim); border: 1px solid var(--border); padding: 0 5px; border-radius: 4px; }
.c-head { display: flex; align-items: center; gap: 6px; margin-bottom: 6px; }
.c-cost { width: 24px; height: 24px; border-radius: 50%; background: radial-gradient(circle at 35% 30%, #ffd479, #ff6b2b 65%, #8f2208); color: #160904; font-weight: 900; font-size: 13px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.c-name { font-weight: 700; font-size: 13px; }
.c-name.up { color: #72f295; }
.c-art { width: 100%; aspect-ratio: 4/3; border-radius: 5px; overflow: hidden; margin-bottom: 6px; position: relative; }
.c-art img { width: 100%; height: 100%; object-fit: cover; display: block; }
.c-cat { position: absolute; right: 4px; bottom: 4px; font-size: 9px; padding: 1px 5px; border-radius: 3px; background: rgba(8, 12, 18, 0.84); color: #c2d4e8; }
.c-body { font-size: 11px; line-height: 1.42; color: #cad6e3; min-height: 46px; background: rgba(0, 0, 0, 0.28); border-radius: 5px; padding: 5px 6px; }
:deep(.dmg-hl) { font-weight: 800; font-size: 13px; color: #fff; }
:deep(.dmg-hl.boost) { color: #ffbe55; }
:deep(.dmg-hl.max) { color: #ff6b2b; }

.modal-backdrop { position: fixed; inset: 0; z-index: 35; background: rgba(5, 8, 13, 0.8); backdrop-filter: blur(5px); display: flex; align-items: center; justify-content: center; pointer-events: auto; }
.modal-box { width: min(740px, 94vw); background: rgba(12, 18, 27, 0.96); border: 1px solid rgba(255, 175, 90, 0.35); border-radius: 14px; padding: 24px 28px; text-align: center; }
.sub { font-size: 13px; color: var(--dim); margin: 6px 0 18px; }
.choice-row { display: flex; justify-content: center; gap: 14px; flex-wrap: wrap; margin-bottom: 18px; }
.repair-card { width: 205px; background: rgba(24, 33, 46, 0.9); border: 1px solid var(--border); border-radius: 10px; padding: 16px; cursor: pointer; text-align: left; }
.repair-card:hover { border-color: var(--ember-gold); transform: translateY(-3px); }
.repair-card h3 { font-size: 15px; margin-bottom: 6px; color: #ffcf7d; }
.repair-card p { font-size: 12px; color: var(--dim); }
.tel-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-bottom: 20px; }
.tile { background: rgba(22, 30, 42, 0.85); border: 1px solid var(--border); border-radius: 8px; padding: 10px; }
.num { font-size: 20px; font-weight: 800; color: var(--ember-gold); }
</style>
