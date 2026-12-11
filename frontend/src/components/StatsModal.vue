<script setup lang="ts">
import { useGameStore } from '../stores/gameStore';

const store = useGameStore();
defineProps<{ open: boolean }>();
const emit = defineEmits<{ (e: 'close'): void }>();
</script>

<template>
  <div v-if="open" class="backdrop" @click.self="emit('close')">
    <div class="box">
      <h2>服务端埋点与数据看板（/api/stats/overview）</h2>
      <p class="sub">数据实时聚合自 Spring Boot 后端 <code>run_telemetry</code> 表</p>

      <div v-if="store.stats" class="grid">
        <div class="tile"><div class="num">{{ store.stats.totalRuns }}</div><div class="lbl">总完成局数</div></div>
        <div class="tile"><div class="num">{{ store.stats.winRate }}%</div><div class="lbl">通关率</div></div>
        <div class="tile"><div class="num">{{ store.stats.avgTurns }}</div><div class="lbl">平均回合数</div></div>
        <div class="tile"><div class="num">{{ store.stats.avgOverheatTurns }}</div><div class="lbl">平均过热回合</div></div>
      </div>

      <div v-if="store.stats && store.stats.recentRuns.length" class="list">
        <div v-for="r in store.stats.recentRuns" :key="r.runId" class="row">
          <span>{{ r.won ? '🔥 通关' : '❄️ 失败' }} · Seed {{ r.seed }} · {{ store.moduleMap[r.moduleId]?.name || '基础车体' }}</span>
          <span>{{ r.turns }} 回合 · {{ r.durationSec }}s · 剩余 {{ r.finalHp }} 耐久</span>
        </div>
      </div>
      <div v-else class="empty">暂无已结算战局，先打完一局即可看到实时后端埋点统计！</div>

      <button class="btn-primary" @click="emit('close')">关闭</button>
    </div>
  </div>
</template>

<style scoped>
.backdrop {
  position: fixed;
  inset: 0;
  z-index: 40;
  background: rgba(5, 8, 13, 0.8);
  backdrop-filter: blur(5px);
  display: flex;
  align-items: center;
  justify-content: center;
}
.box {
  width: min(720px, 92vw);
  background: rgba(12, 18, 27, 0.96);
  border: 1px solid rgba(255, 175, 90, 0.35);
  border-radius: 14px;
  padding: 24px 28px;
  text-align: center;
}
.sub {
  font-size: 12px;
  color: var(--dim);
  margin: 6px 0 18px;
}
.grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin-bottom: 16px;
}
.tile {
  background: rgba(22, 30, 42, 0.85);
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 10px;
}
.num {
  font-size: 20px;
  font-weight: 800;
  color: var(--ember-gold);
}
.lbl {
  font-size: 11px;
  color: var(--dim);
  margin-top: 2px;
}
.list {
  max-height: 190px;
  overflow-y: auto;
  text-align: left;
  font-size: 12px;
  color: var(--dim);
  margin-bottom: 18px;
}
.row {
  display: flex;
  justify-content: space-between;
  padding: 7px 8px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}
.empty {
  padding: 20px 0;
  font-size: 13px;
  color: var(--dim);
  margin-bottom: 12px;
}
</style>
