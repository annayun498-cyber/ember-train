<script setup lang="ts">
import { ref, computed } from 'vue';
import { useGameStore } from '../stores/gameStore';

const store = useGameStore();
const seedInput = ref<number>(Math.floor(100000 + Math.random() * 899999));
const packToast = ref<string | null>(null);

function randomizeSeed() {
  seedInput.value = Math.floor(100000 + Math.random() * 899999);
}

const groupedDeck = computed(() => {
  const counts: Record<string, number> = {};
  (store.garage?.presetDeck || []).forEach((id) => {
    counts[id] = (counts[id] || 0) + 1;
  });
  return Object.entries(counts).map(([id, count]) => ({
    card: store.cardMap[id],
    count,
  }));
});

const lockedCount = computed(() => {
  if (!store.config || !store.garage) return 0;
  return store.config.rewardPoolIds.filter((id) => !store.garage!.unlockedCards.includes(id)).length;
});

const startHp = computed(() => {
  const mod = store.garage?.selectedModuleId;
  const lv = mod ? (store.garage?.moduleLevels[mod] || 0) : 0;
  if (mod === 'reinforced_hull' && lv >= 2) return 48;
  if (mod === 'reinforced_hull' && lv >= 1) return 46;
  return 42;
});

const startHeat = computed(() => {
  const mod = store.garage?.selectedModuleId;
  const lv = mod ? (store.garage?.moduleLevels[mod] || 0) : 0;
  return mod === 'pressurized_car' && lv >= 1 ? 60 : 50;
});

async function handleOpenPack() {
  const unlockedName = await store.openPack();
  if (unlockedName) {
    packToast.value = `🎉 开包解锁新卡：「${unlockedName}」（已永久加入车库卡库）`;
    setTimeout(() => (packToast.value = null), 3600);
  }
}

function swapIntoDeck(newCardId: string) {
  if (!store.garage) return;
  const newDef = store.cardMap[newCardId];
  if (!newDef) return;
  const deck = [...store.garage.presetDeck];
  // Find a card of the same category (different id) to swap out
  const replaceIdx = deck.findIndex((id) => id !== newCardId && store.cardMap[id]?.category === newDef.category);
  if (replaceIdx >= 0) {
    deck[replaceIdx] = newCardId;
    store.saveDeck(deck);
  }
}
</script>

<template>
  <div v-if="store.garage && store.config" class="garage-screen">
    <div class="topbar">
      <div class="left-group">
        <button class="btn-ghost" @click="store.screen = 'title'">← 返回主界面</button>
        <strong>避难站地下车库 · 发车整备</strong>
        <span class="supply-pill">物资：{{ store.garage.supplies }} 份</span>
      </div>
      <div class="seed-box">
        <span>Seed:</span>
        <input v-model.number="seedInput" type="number" />
        <button class="btn-ghost" style="padding: 5px 10px; font-size: 12px" @click="randomizeSeed">随机</button>
      </div>
    </div>

    <div v-if="packToast" class="toast">{{ packToast }}</div>

    <div class="mid">
      <!-- Left: Deck & Card Pack -->
      <div class="panel">
        <div class="panel-title">
          <span>起始牌组（8 张）</span>
          <span class="sub">3 武器 · 2 防御 · 3 锅炉</span>
        </div>
        <div class="deck-list">
          <div v-for="item in groupedDeck" :key="item.card?.id" class="deck-row">
            <div>
              <span class="mini-cost">{{ item.card?.cost }}</span>
              <strong>{{ item.card?.name }}</strong>
              <span class="cat">{{ item.card?.categoryLabel }}</span>
            </div>
            <span class="cnt">×{{ item.count }}</span>
          </div>
        </div>

        <div class="pack-section">
          <div class="panel-title" style="margin-top: 12px">
            <span>车库卡包（事务 + 幂等）</span>
            <span class="sub">未解锁 {{ lockedCount }} 张</span>
          </div>
          <button
            class="btn-ghost"
            style="width: 100%; border-color: rgba(255, 190, 85, 0.5); color: #ffcf7d"
            :disabled="store.busy || lockedCount === 0 || store.garage.supplies < 3"
            @click="handleOpenPack"
          >
            📦 花 3 物资开卡包
          </button>

          <div
            v-if="store.garage.unlockedCards.some((id) => !store.config!.starterDeckIds.includes(id))"
            class="unlocked-swaps"
          >
            <div class="sub" style="margin: 8px 0 4px">点击已解锁扩展卡替换进起始牌组：</div>
            <div class="chip-wrap">
              <button
                v-for="id in store.garage.unlockedCards.filter((c) => !store.config!.starterDeckIds.includes(c))"
                :key="id"
                class="chip"
                :disabled="store.busy"
                @click="swapIntoDeck(id)"
              >
                + {{ store.cardMap[id]?.name }}
              </button>
            </div>
          </div>
        </div>
      </div>

      <!-- Right: Modules -->
      <div class="panel" style="width: 320px">
        <div class="panel-title">
          <span>列车改装槽（解锁 3 / 升 Lv2 4 物资）</span>
        </div>
        <div class="mod-stack">
          <div
            v-for="mod in store.config.modules"
            :key="mod.id"
            class="mod-card"
            :class="{ selected: store.garage.selectedModuleId === mod.id }"
          >
            <div class="mod-head">
              <strong>{{ mod.name }}</strong>
              <span class="mod-lv">
                {{ (store.garage.moduleLevels[mod.id] || 0) === 0 ? '未解锁' : `Lv.${store.garage.moduleLevels[mod.id]}` }}
              </span>
            </div>
            <p class="mod-desc">
              {{ (store.garage.moduleLevels[mod.id] || 0) >= 2 ? mod.lv2Desc : mod.lv1Desc }}
            </p>
            <div class="mod-actions">
              <button
                v-if="(store.garage.moduleLevels[mod.id] || 0) >= 1"
                class="btn-ghost"
                style="padding: 4px 10px; font-size: 11px"
                :disabled="store.busy || store.garage.selectedModuleId === mod.id"
                @click="store.selectModule(mod.id)"
              >
                {{ store.garage.selectedModuleId === mod.id ? '已装备' : '装备' }}
              </button>
              <button
                v-if="(store.garage.moduleLevels[mod.id] || 0) < 2"
                class="btn-ghost"
                style="padding: 4px 10px; font-size: 11px; border-color: rgba(255, 150, 60, 0.5); color: #ffbe55"
                :disabled="
                  store.busy ||
                  store.garage.supplies < ((store.garage.moduleLevels[mod.id] || 0) === 0 ? mod.unlockCost : mod.upgradeCost)
                "
                @click="store.upgradeModule(mod.id)"
              >
                {{
                  (store.garage.moduleLevels[mod.id] || 0) === 0
                    ? `解锁 (${mod.unlockCost} 物资)`
                    : `升 Lv2 (${mod.upgradeCost} 物资)`
                }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="bottombar">
      <div class="specs">
        <span>出发耐久 <strong class="hl">{{ startHp }} / {{ startHp }}</strong></span>
        <span>开战热量 <strong class="hl">{{ startHeat }}%</strong></span>
        <span>当前模块 <strong class="hl">{{ store.moduleMap[store.garage.selectedModuleId]?.name || '无（基础车体）' }}</strong></span>
      </div>
      <button class="btn-primary" :disabled="store.busy" @click="store.startRun(seedInput)">
        🔥 点火发车 →
      </button>
    </div>
  </div>
</template>

<style scoped>
.garage-screen {
  position: absolute;
  inset: 0;
  z-index: 22;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 18px 24px 20px;
  background: radial-gradient(circle at 50% 52%, rgba(6, 9, 14, 0.12) 20%, rgba(6, 9, 14, 0.86) 100%);
}
.topbar,
.bottombar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: rgba(10, 15, 22, 0.88);
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 10px 18px;
  backdrop-filter: blur(8px);
}
.left-group {
  display: flex;
  align-items: center;
  gap: 12px;
}
.supply-pill {
  font-size: 12px;
  font-weight: 700;
  color: var(--ember-gold);
  background: rgba(255, 190, 85, 0.14);
  border: 1px solid rgba(255, 190, 85, 0.4);
  padding: 3px 10px;
  border-radius: 999px;
}
.seed-box {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--dim);
}
.seed-box input {
  width: 90px;
  background: #0d131c;
  border: 1px solid var(--border);
  border-radius: 6px;
  color: #fff;
  padding: 5px 8px;
  font-family: Consolas, monospace;
}
.toast {
  align-self: center;
  background: rgba(255, 107, 43, 0.22);
  border: 1px solid var(--ember);
  padding: 6px 16px;
  border-radius: 999px;
  font-size: 13px;
  color: #ffe3c4;
}
.mid {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex: 1;
  padding: 12px 0;
  pointer-events: none;
}
.panel {
  pointer-events: auto;
  width: 295px;
  background: rgba(10, 15, 22, 0.9);
  border: 1px solid rgba(140, 166, 194, 0.28);
  border-radius: 12px;
  padding: 14px;
  backdrop-filter: blur(8px);
  box-shadow: 0 14px 36px rgba(0, 0, 0, 0.65);
}
.panel-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  font-weight: 700;
  color: var(--ember-gold);
  margin-bottom: 8px;
}
.sub {
  font-size: 11px;
  color: var(--dim);
  font-weight: 400;
}
.deck-list {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.deck-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 5px 8px;
  background: rgba(22, 30, 42, 0.72);
  border-radius: 6px;
  font-size: 12px;
}
.mini-cost {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffd479, #ff6b2b);
  color: #160904;
  font-weight: 900;
  font-size: 11px;
  margin-right: 6px;
}
.cat {
  color: var(--dim);
  font-size: 11px;
  margin-left: 4px;
}
.cnt {
  color: var(--ember-gold);
  font-weight: 700;
}
.chip-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.chip {
  background: rgba(124, 196, 232, 0.16);
  color: var(--frost);
  border: 1px solid rgba(124, 196, 232, 0.4);
  border-radius: 5px;
  padding: 3px 8px;
  font-size: 11px;
  cursor: pointer;
}
.mod-stack {
  display: flex;
  flex-direction: column;
  gap: 9px;
}
.mod-card {
  background: rgba(20, 28, 39, 0.88);
  border: 1px solid rgba(140, 166, 194, 0.25);
  border-left: 3px solid rgba(140, 166, 194, 0.4);
  border-radius: 8px;
  padding: 10px 12px;
}
.mod-card.selected {
  background: rgba(255, 107, 43, 0.16);
  border-color: var(--ember);
  border-left-width: 4px;
}
.mod-head {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  margin-bottom: 4px;
}
.mod-lv {
  font-size: 11px;
  color: var(--frost);
}
.mod-desc {
  font-size: 11.5px;
  color: var(--dim);
  line-height: 1.4;
  margin-bottom: 8px;
}
.mod-actions {
  display: flex;
  gap: 6px;
}
.specs {
  display: flex;
  gap: 18px;
  font-size: 13px;
  color: var(--dim);
}
.hl {
  color: var(--ember-gold);
  margin-left: 4px;
}
</style>
