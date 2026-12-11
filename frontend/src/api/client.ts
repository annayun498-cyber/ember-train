import type { GameConfig, GarageState, RunResponse, StatsOverview } from '../types/game';

const TOKEN_KEY = 'ember_train_player_token';

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setStoredToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token);
}

async function request<T>(url: string, options: RequestInit = {}): Promise<T> {
  const token = getStoredToken();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(options.headers as Record<string, string> | undefined),
  };
  if (token) {
    headers['X-Player-Token'] = token;
  }
  const res = await fetch(url, { ...options, headers });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `HTTP ${res.status}`);
  }
  return data as T;
}

export const api = {
  getConfig: () => request<GameConfig>('/api/config'),

  createGuest: (nickname?: string) =>
    request<GarageState>('/api/auth/guest', {
      method: 'POST',
      body: JSON.stringify({ nickname }),
    }),

  getGarage: () => request<GarageState>('/api/garage'),

  updateDeckAndModule: (deckIds: string[] | null, selectedModuleId: string | null) =>
    request<GarageState>('/api/garage/deck', {
      method: 'PUT',
      body: JSON.stringify({ deckIds, selectedModuleId }),
    }),

  upgradeModule: (moduleId: string, idempotencyKey: string) =>
    request<GarageState>(`/api/garage/modules/${moduleId}/upgrade`, {
      method: 'POST',
      headers: { 'X-Idempotency-Key': idempotencyKey },
    }),

  openCardPack: (idempotencyKey: string) =>
    request<GarageState>('/api/garage/packs/open', {
      method: 'POST',
      headers: { 'X-Idempotency-Key': idempotencyKey },
    }),

  startRun: (seed?: number) =>
    request<RunResponse>('/api/runs', {
      method: 'POST',
      body: JSON.stringify(seed ? { seed } : {}),
    }),

  getRun: (runId: string) => request<RunResponse>(`/api/runs/${runId}`),

  applyAction: (runId: string, payload: Record<string, any>) =>
    request<RunResponse>(`/api/runs/${runId}/actions`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getStatsOverview: () => request<StatsOverview>('/api/stats/overview'),
};
