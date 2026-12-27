import { defineStore } from 'pinia';
import { ref, computed } from 'vue';
import { api, getStoredToken, setStoredToken } from '../api/client';
import type { CardDef, GameConfig, GameEvent, GarageState, ModuleDef, RunResponse, StatsOverview } from '../types/game';

export const useGameStore = defineStore('game', () => {
  const screen = ref<'title' | 'garage' | 'battle'>('title');
  const config = ref<GameConfig | null>(null);
  const garage = ref<GarageState | null>(null);
  const activeRun = ref<RunResponse | null>(null);
  const stats = ref<StatsOverview | null>(null);
  const busy = ref(false);
  const errorMsg = ref<string | null>(null);
  const lastEvents = ref<GameEvent[]>([]);
  const eventTick = ref(0);

  const cardMap = computed<Record<string, CardDef>>(() => {
    const map: Record<string, CardDef> = {};
    config.value?.cards.forEach((c) => (map[c.id] = c));
    return map;
  });

  const moduleMap = computed<Record<string, ModuleDef>>(() => {
    const map: Record<string, ModuleDef> = {};
    config.value?.modules.forEach((m) => (map[m.id] = m));
    return map;
  });

  async function bootstrap() {
    if (busy.value) return;
    busy.value = true;
    errorMsg.value = null;
    try {
      config.value = await api.getConfig();
      if (getStoredToken()) {
        try {
          garage.value = await api.getGarage();
        } catch (error) {
          // Only replace a guest the server explicitly rejects. Keep the token on network errors.
          if (!(error instanceof Error) || error.message !== 'Invalid player token') throw error;
          const guest = await api.createGuest();
          if (guest.token) setStoredToken(guest.token);
          garage.value = guest;
        }
      } else {
        const guest = await api.createGuest();
        if (guest.token) setStoredToken(guest.token);
        garage.value = guest;
      }
    } catch (e: any) {
      errorMsg.value = e.message || '暂时无法连接服务器，请稍后重试。';
    } finally {
      busy.value = false;
    }
  }

  async function refreshGarage() {
    garage.value = await api.getGarage();
  }

  async function selectModule(moduleId: string) {
    if (busy.value) return;
    busy.value = true;
    try {
      garage.value = await api.updateDeckAndModule(null, moduleId);
    } catch (e: any) {
      errorMsg.value = e.message;
    } finally {
      busy.value = false;
    }
  }

  async function upgradeModule(moduleId: string) {
    if (busy.value) return;
    busy.value = true;
    try {
      const key = `mod_${moduleId}_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
      garage.value = await api.upgradeModule(moduleId, key);
    } catch (e: any) {
      errorMsg.value = e.message;
    } finally {
      busy.value = false;
    }
  }

  async function openPack(): Promise<string | null> {
    if (busy.value) return null;
    busy.value = true;
    try {
      const key = `pack_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
      const res = await api.openCardPack(key);
      garage.value = res;
      return res.unlockedCardName || null;
    } catch (e: any) {
      errorMsg.value = e.message;
      return null;
    } finally {
      busy.value = false;
    }
  }

  async function saveDeck(deckIds: string[]) {
    if (busy.value) return;
    busy.value = true;
    try {
      garage.value = await api.updateDeckAndModule(deckIds, null);
    } catch (e: any) {
      errorMsg.value = e.message;
    } finally {
      busy.value = false;
    }
  }

  async function startRun(seed?: number) {
    if (busy.value) return;
    busy.value = true;
    try {
      activeRun.value = await api.startRun(seed);
      lastEvents.value = [];
      screen.value = 'battle';
    } catch (e: any) {
      errorMsg.value = e.message;
    } finally {
      busy.value = false;
    }
  }

  async function resumeActiveRun() {
    if (!garage.value?.activeRunId || busy.value) return;
    busy.value = true;
    try {
      activeRun.value = await api.getRun(garage.value.activeRunId);
      lastEvents.value = [];
      screen.value = 'battle';
    } catch (e: any) {
      errorMsg.value = e.message;
    } finally {
      busy.value = false;
    }
  }

  async function dispatchAction(payload: Record<string, any>) {
    if (!activeRun.value || busy.value) return;
    busy.value = true;
    try {
      const res = await api.applyAction(activeRun.value.runId, {
        ...payload,
        expectedSeq: activeRun.value.actionSeq,
      });
      activeRun.value = res;
      lastEvents.value = res.events || [];
      eventTick.value += 1;
      if (res.state.phase === 'victory' || res.state.phase === 'defeat') {
        await refreshGarage();
      }
    } catch (e: any) {
      errorMsg.value = e.message;
    } finally {
      busy.value = false;
    }
  }

  async function loadStats() {
    stats.value = await api.getStatsOverview();
  }

  function clearError() {
    errorMsg.value = null;
  }

  return {
    screen,
    config,
    garage,
    activeRun,
    stats,
    busy,
    errorMsg,
    lastEvents,
    eventTick,
    cardMap,
    moduleMap,
    bootstrap,
    refreshGarage,
    selectModule,
    upgradeModule,
    openPack,
    saveDeck,
    startRun,
    resumeActiveRun,
    dispatchAction,
    loadStats,
    clearError,
  };
});
