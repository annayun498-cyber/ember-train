<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue';
import { useGameStore } from './stores/gameStore';
import TitleScreen from './components/TitleScreen.vue';
import GarageScreen from './components/GarageScreen.vue';
import BattleScreen from './components/BattleScreen.vue';
import StatsModal from './components/StatsModal.vue';

const store = useGameStore();
const rulesOpen = ref(false);
const statsOpen = ref(false);
const shaking = ref(false);
const enemyHit = ref(false);
const trainHit = ref(false);

const canvasRef = ref<HTMLCanvasElement | null>(null);
const heroRigRef = ref<HTMLDivElement | null>(null);
const trainRigRef = ref<HTMLDivElement | null>(null);
const enemyRigRef = ref<HTMLDivElement | null>(null);
const bgRef = ref<HTMLDivElement | null>(null);

const bgStyle = computed(() => ({
  backgroundImage:
    store.screen === 'battle'
      ? 'url("/assets/scenes/bg-underground-track.jpg")'
      : 'url("/assets/scenes/bg-garage.jpg")',
}));

const heatOpacity = computed(() => {
  if (store.screen !== 'battle') return 0;
  const h = store.activeRun?.state.battle?.heat ?? 50;
  return h >= 90 ? 0.88 : h >= 70 ? 0.45 : h >= 60 ? 0.14 : 0;
});

async function openStats() {
  await store.loadStats();
  statsOpen.value = true;
}

// --- Route 1 Dynamic Canvas FX (Parallax + Particles + Beams) ---
const fx = {
  mouseX: 0, mouseY: 0, sx: 0, sy: 0,
  trainRecoil: 0, enemyRecoil: 0,
  particles: [] as any[],
  beams: [] as any[],
};

function spawnSparks(cx: number, cy: number, count: number, type: 'spark' | 'shard') {
  for (let i = 0; i < count; i++) {
    const a = Math.random() * Math.PI * 2;
    const s = 110 + Math.random() * 320;
    fx.particles.push({
      type, x: cx, y: cy,
      vx: Math.cos(a) * s, vy: Math.sin(a) * s - 50,
      size: type === 'shard' ? 3 + Math.random() * 4 : 2 + Math.random() * 3,
      life: 0, maxLife: 0.4 + Math.random() * 0.4,
    });
  }
}

function handleFxEvents(events: any[]) {
  const tRect = trainRigRef.value?.getBoundingClientRect();
  const eRect = enemyRigRef.value?.getBoundingClientRect();
  const tx = tRect ? tRect.left + tRect.width * 0.55 : window.innerWidth * 0.22;
  const ty = tRect ? tRect.top + tRect.height * 0.45 : window.innerHeight * 0.55;
  const ex = eRect ? eRect.left + eRect.width * 0.45 : window.innerWidth * 0.78;
  const ey = eRect ? eRect.top + eRect.height * 0.45 : window.innerHeight * 0.5;

  for (const ev of events) {
    if (ev.type === 'CARD_PLAYED' && ev.data?.category === 'weapon') {
      fx.trainRecoil = -16;
      fx.beams.push({ x1: tx + 50, y1: ty - 10, x2: ex - 20, y2: ey, life: 0, maxLife: 0.3, color: 'fire' });
    } else if (ev.type === 'ENEMY_DAMAGED') {
      spawnSparks(ex, ey, ev.data?.boosted ? 36 : 22, 'spark');
      fx.enemyRecoil = 22;
      enemyHit.value = true;
      shaking.value = true;
      setTimeout(() => (enemyHit.value = false), 140);
      setTimeout(() => (shaking.value = false), 340);
    } else if (ev.type === 'ARMOR_SHRED' || ev.type === 'ENEMY_ARMOR_HIT') {
      spawnSparks(ex - 20, ey, 18, 'shard');
    } else if (ev.type === 'PLAYER_DAMAGED' || ev.type === 'BOILER_DAMAGE') {
      spawnSparks(tx, ty, 24, 'spark');
      fx.trainRecoil = -20;
      trainHit.value = true;
      shaking.value = true;
      setTimeout(() => (trainHit.value = false), 150);
      setTimeout(() => (shaking.value = false), 340);
    }
  }
}

let raf = 0;
let lastT = performance.now();
let snowAcc = 0;

function onMouseMove(e: MouseEvent) {
  fx.mouseX = (e.clientX / window.innerWidth - 0.5) * 2;
  fx.mouseY = (e.clientY / window.innerHeight - 0.5) * 2;
}

function animate(now: number) {
  const dt = Math.min(0.05, (now - lastT) / 1000);
  lastT = now;
  const t = now / 1000;

  fx.sx += (fx.mouseX - fx.sx) * 0.08;
  fx.sy += (fx.mouseY - fx.sy) * 0.08;
  fx.trainRecoil *= Math.pow(0.001, dt);
  fx.enemyRecoil *= Math.pow(0.001, dt);

  if (bgRef.value) {
    bgRef.value.style.transform = `translate3d(${-fx.sx * 12}px, ${-fx.sy * 7}px, 0)`;
  }
  if (heroRigRef.value) {
    const idleY = Math.sin(t * 2.0) * 3;
    heroRigRef.value.style.transform = `translate3d(${-fx.sx * 16}px, ${idleY - fx.sy * 8}px, 0)`;
  }
  if (trainRigRef.value) {
    const ty = Math.sin(t * 2.5) * 3.5;
    trainRigRef.value.style.transform = `translate3d(${fx.trainRecoil - fx.sx * 24}px, ${ty - fx.sy * 12}px, 0)`;
  }
  if (enemyRigRef.value) {
    const exposed = store.activeRun?.state.battle?.enemy.exposed;
    const ey = Math.sin(t * (exposed ? 4.4 : 2.1) + 1) * 4.5;
    enemyRigRef.value.style.transform = `translate3d(${fx.enemyRecoil - fx.sx * 18}px, ${ey - fx.sy * 9}px, 0)`;
  }

  const canvas = canvasRef.value;
  if (canvas) {
    if (canvas.width !== window.innerWidth || canvas.height !== window.innerHeight) {
      canvas.width = window.innerWidth;
      canvas.height = window.innerHeight;
    }
    const ctx = canvas.getContext('2d')!;
    ctx.clearRect(0, 0, canvas.width, canvas.height);

    snowAcc += dt;
    if (snowAcc > 0.14) {
      fx.particles.push({
        type: 'snow', x: Math.random() * canvas.width, y: -8,
        vx: -16 - Math.random() * 18, vy: 28 + Math.random() * 28,
        size: 1.4 + Math.random() * 2.2, life: 0, maxLife: 5,
      });
      snowAcc = 0;
    }

    for (let i = fx.beams.length - 1; i >= 0; i--) {
      const b = fx.beams[i];
      b.life += dt;
      if (b.life >= b.maxLife) { fx.beams.splice(i, 1); continue; }
      const p = 1 - b.life / b.maxLife;
      ctx.save();
      ctx.globalCompositeOperation = 'lighter';
      ctx.strokeStyle = `rgba(255, 96, 24, ${p * 0.8})`;
      ctx.lineWidth = 34 * p;
      ctx.lineCap = 'round';
      ctx.beginPath(); ctx.moveTo(b.x1, b.y1); ctx.lineTo(b.x2, b.y2); ctx.stroke();
      ctx.strokeStyle = `rgba(255, 245, 210, ${p})`;
      ctx.lineWidth = 10 * p;
      ctx.beginPath(); ctx.moveTo(b.x1, b.y1); ctx.lineTo(b.x2, b.y2); ctx.stroke();
      ctx.restore();
    }

    for (let i = fx.particles.length - 1; i >= 0; i--) {
      const pt = fx.particles[i];
      pt.life += dt;
      if (pt.life >= pt.maxLife) { fx.particles.splice(i, 1); continue; }
      const prog = pt.life / pt.maxLife;
      pt.x += pt.vx * dt; pt.y += pt.vy * dt;
      if (pt.type !== 'snow') pt.vy += 420 * dt;
      ctx.save();
      if (pt.type === 'spark') {
        ctx.globalCompositeOperation = 'lighter';
        ctx.fillStyle = `rgba(255, 200, 90, ${1 - prog})`;
        ctx.beginPath(); ctx.arc(pt.x, pt.y, pt.size, 0, Math.PI * 2); ctx.fill();
      } else if (pt.type === 'shard') {
        ctx.globalCompositeOperation = 'lighter';
        ctx.fillStyle = `rgba(140, 220, 255, ${1 - prog})`;
        ctx.fillRect(pt.x, pt.y, pt.size, pt.size * 0.6);
      } else {
        ctx.fillStyle = `rgba(215, 235, 255, ${(1 - prog) * 0.34})`;
        ctx.beginPath(); ctx.arc(pt.x, pt.y, pt.size, 0, Math.PI * 2); ctx.fill();
      }
      ctx.restore();
    }
  }

  raf = requestAnimationFrame(animate);
}

onMounted(() => {
  store.bootstrap();
  window.addEventListener('mousemove', onMouseMove);
  raf = requestAnimationFrame(animate);
});
onUnmounted(() => {
  window.removeEventListener('mousemove', onMouseMove);
  cancelAnimationFrame(raf);
});
</script>

<template>
  <div class="stage" :class="{ shake: shaking }">
    <div ref="bgRef" class="bg-layer" :class="{ battle: store.screen === 'battle' }" :style="bgStyle" />
    <div class="vignette" />
    <div class="heat-vignette" :style="{ opacity: heatOpacity }" />
    <canvas ref="canvasRef" class="fx-canvas" />

    <!-- Hero Train (Title & Garage) -->
    <div v-if="store.screen !== 'battle'" class="hero-train" :class="{ 'in-garage': store.screen === 'garage' }">
      <div ref="heroRigRef" class="rig">
        <img src="/assets/units/player-train-cutout.png" alt="余烬号" />
      </div>
    </div>

    <!-- Battle Units (Staggered 3/4 Depth Planes) -->
    <template v-if="store.screen === 'battle' && store.activeRun?.state.battle">
      <div class="unit-anchor train-pos">
        <div ref="trainRigRef" class="rig" :class="{ hit: trainHit }">
          <img src="/assets/units/player-train-cutout.png" alt="余烬号" />
        </div>
      </div>
      <div class="unit-anchor enemy-pos">
        <div ref="enemyRigRef" class="rig" :class="{ hit: enemyHit }">
          <img :src="store.activeRun.state.battle.enemy.art" :alt="store.activeRun.state.battle.enemy.name" />
        </div>
      </div>
    </template>

    <!-- Screens -->
    <TitleScreen v-if="store.screen === 'title'" @open-rules="rulesOpen = true" @open-stats="openStats" />
    <GarageScreen v-else-if="store.screen === 'garage'" />
    <BattleScreen v-else-if="store.screen === 'battle'" @fx-events="handleFxEvents" />

    <!-- Error Banner -->
    <div v-if="store.errorMsg" class="err-toast" @click="store.clearError()">
      ⚠ {{ store.errorMsg }}（点击关闭）
    </div>

    <!-- Rules Modal -->
    <div v-if="rulesOpen" class="modal-backdrop" @click.self="rulesOpen = false">
      <div class="modal-box">
        <h2>锅炉热量与战斗规则</h2>
        <p style="font-size: 13px; color: var(--dim); margin: 8px 0 16px">
          0～59% 常温 ｜ 60～69% 安全增压（+50%伤）｜ 70～89% 过热（-3炉损）｜ 90～100% 极限（-6炉损，超压射流爆发）
        </p>
        <p style="font-size: 13px; color: #c8d6e5; margin-bottom: 18px">
          每张牌先按出牌前热量结算再调温；悬停手牌可本地 Dry-Run 实时预览全手牌联动伤害；所有出牌与物资交易均由 Spring Boot 后端权威校验并持久化。
        </p>
        <button class="btn-primary" @click="rulesOpen = false">明白了</button>
      </div>
    </div>

    <StatsModal :open="statsOpen" @close="statsOpen = false" />
  </div>
</template>

<style scoped>
.stage { position: relative; width: 100vw; height: 100vh; overflow: hidden; }
.stage.shake { animation: shake 0.34s both; }
@keyframes shake {
  0%, 100% { transform: translate3d(0, 0, 0); }
  20% { transform: translate3d(-9px, 5px, 0); }
  40% { transform: translate3d(9px, -5px, 0); }
  60% { transform: translate3d(-6px, -3px, 0); }
}
.bg-layer { position: absolute; left: -2%; right: -2%; top: -2%; bottom: -2%; background-size: cover; background-position: center bottom; filter: brightness(0.86) contrast(1.05); }
.bg-layer.battle { bottom: 205px; }
.vignette { position: absolute; inset: 0; pointer-events: none; background: radial-gradient(circle at 50% 42%, transparent 35%, rgba(4, 7, 11, 0.82) 100%); z-index: 4; }
.heat-vignette { position: absolute; inset: 0; pointer-events: none; background: radial-gradient(circle at 50% 50%, transparent 45%, rgba(255, 65, 18, 0.36) 84%, rgba(255, 25, 0, 0.65) 100%); mix-blend-mode: screen; transition: opacity 0.35s; z-index: 5; }
.fx-canvas { position: absolute; inset: 0; pointer-events: none; z-index: 7; }

.hero-train { position: absolute; right: 4%; bottom: 12%; height: min(56vh, 480px); z-index: 21; pointer-events: none; transition: all 0.5s cubic-bezier(0.22, 1, 0.36, 1); }
.hero-train.in-garage { right: 50%; transform: translateX(50%); bottom: 18%; height: min(44vh, 380px); }
.unit-anchor { position: absolute; pointer-events: none; }
.train-pos { left: 3%; bottom: 248px; height: min(38vh, 330px); z-index: 4; }
.enemy-pos { right: 4%; bottom: 290px; height: min(36vh, 315px); z-index: 3; }

.rig { height: 100%; will-change: transform; }
.rig img { height: 100%; width: auto; display: block; filter: drop-shadow(0 12px 24px rgba(0, 0, 0, 0.8)); transition: filter 0.12s; }
.rig.hit img { filter: brightness(2.5) contrast(1.2) drop-shadow(0 0 26px rgba(255, 160, 60, 0.95)); }

.err-toast { position: fixed; top: 16px; left: 50%; transform: translateX(-50%); z-index: 60; background: rgba(210, 45, 35, 0.94); color: #fff; padding: 8px 18px; border-radius: 8px; font-size: 13px; cursor: pointer; box-shadow: 0 8px 24px rgba(0, 0, 0, 0.6); }
.modal-backdrop { position: fixed; inset: 0; z-index: 45; background: rgba(5, 8, 13, 0.8); backdrop-filter: blur(5px); display: flex; align-items: center; justify-content: center; }
.modal-box { width: min(640px, 92vw); background: rgba(12, 18, 27, 0.96); border: 1px solid rgba(255, 175, 90, 0.35); border-radius: 14px; padding: 24px 28px; text-align: center; }
</style>
