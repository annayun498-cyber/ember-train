<script setup lang="ts">
import { useGameStore } from '../stores/gameStore';

const store = useGameStore();
const emit = defineEmits<{
  (e: 'open-rules'): void;
  (e: 'open-stats'): void;
}>();
</script>

<template>
  <div class="title-screen">
    <div class="title-left">
      <div class="eyebrow">SUBTERRANEAN RAIL · SECTOR 04</div>
      <div class="logo">余烬列车</div>
      <div class="logo-en">EMBER TRAIN</div>
      <p class="tagline">
        驾驶装甲蒸汽列车穿过冰封地下轨道，在升温爆发与过热炉损之间权衡每一张牌，击毁封锁机，为避难站重新接通供暖。
      </p>

      <div class="menu">
        <button
          v-if="store.garage?.activeRunId"
          class="menu-btn resume"
          :disabled="store.busy"
          @click="store.resumeActiveRun()"
        >
          <span>⏯ 继续上次残局（断点续玩）</span>
          <span class="arrow">→</span>
        </button>

        <button v-if="!store.garage" class="menu-btn primary" :disabled="store.busy" @click="store.bootstrap()">
          <span>{{ store.busy ? '正在连接车库…' : '重新连接车库' }}</span>
          <span class="arrow">↻</span>
        </button>
        <button v-else class="menu-btn primary" @click="store.screen = 'garage'">
          <span>▶ 进入车库 · 开始行程</span>
          <span class="arrow">→</span>
        </button>

        <button class="menu-btn" @click="emit('open-rules')">
          <span>⚙ 锅炉与战斗规则</span>
          <span class="arrow">?</span>
        </button>

        <button class="menu-btn" :disabled="!store.garage" @click="emit('open-stats')">
          <span>📊 战绩看板</span>
          <span class="arrow">≡</span>
        </button>
      </div>
    </div>

    <div class="footer">
      EMBER TRAIN · 02 / 在线版
      <span v-if="store.garage"> · 指挥官  {{ store.garage.nickname }} · 物资  {{ store.garage.supplies }}</span>
    </div>
  </div>
</template>

<style scoped>
.title-screen {
  position: absolute;
  inset: 0;
  z-index: 22;
  display: flex;
  align-items: center;
  padding: 0 7vw;
  background: linear-gradient(95deg, rgba(6, 9, 14, 0.92) 0%, rgba(6, 9, 14, 0.68) 42%, rgba(6, 9, 14, 0.12) 100%);
}
.title-left {
  max-width: 480px;
}
.eyebrow {
  display: inline-block;
  font-size: 11px;
  letter-spacing: 3px;
  color: var(--ember-gold);
  margin-bottom: 12px;
  padding: 4px 10px;
  background: rgba(255, 107, 43, 0.12);
  border-left: 3px solid var(--ember);
}
.logo {
  font-size: clamp(46px, 6vw, 72px);
  font-weight: 900;
  letter-spacing: 6px;
  line-height: 1.06;
  background: linear-gradient(180deg, #ffffff 15%, #e2ebf5 52%, #ff9d5c 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  filter: drop-shadow(0 6px 24px rgba(255, 95, 25, 0.35));
}
.logo-en {
  font-size: 13px;
  letter-spacing: 7px;
  color: var(--dim);
  margin: 6px 0 18px;
}
.tagline {
  font-size: 14px;
  line-height: 1.7;
  color: #b8c7d9;
  margin-bottom: 30px;
  border-left: 2px solid rgba(124, 196, 232, 0.35);
  padding-left: 14px;
}
.menu {
  display: flex;
  flex-direction: column;
  gap: 11px;
  width: 300px;
}
.menu-btn {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 13px 18px;
  background: rgba(16, 22, 32, 0.8);
  border: 1px solid rgba(140, 166, 194, 0.25);
  border-left: 3px solid rgba(140, 166, 194, 0.4);
  border-radius: 4px;
  color: var(--text);
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.8px;
  cursor: pointer;
  backdrop-filter: blur(6px);
  transition: all 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}
.menu-btn:hover {
  transform: translateX(8px);
  background: rgba(28, 36, 50, 0.94);
  border-color: rgba(255, 190, 85, 0.55);
  border-left-color: var(--ember);
}
.menu-btn.primary {
  background: linear-gradient(90deg, rgba(220, 68, 22, 0.36), rgba(20, 26, 36, 0.9));
  border-color: rgba(255, 120, 50, 0.55);
  border-left: 4px solid var(--ember);
}
.menu-btn.resume {
  background: linear-gradient(90deg, rgba(64, 158, 255, 0.28), rgba(20, 26, 36, 0.9));
  border-color: rgba(124, 196, 232, 0.55);
  border-left: 4px solid var(--frost);
}
.menu-btn:disabled { cursor: wait; opacity: .64; }
.arrow {
  color: var(--ember-gold);
}
.footer {
  position: absolute;
  left: 7vw;
  bottom: 22px;
  font-size: 11px;
  letter-spacing: 1px;
  color: rgba(146, 164, 184, 0.72);
  font-family: Consolas, monospace;
}
</style>
