import { useSyncExternalStore } from 'react';
import { ApiClient, ApiError, authApi, normalizeBaseUrl, resolveApiBaseUrl } from './api/client';
import type { MeResponse, Role, TokenResponse } from './api/types';

/**
 * Sessao do site (ADR-007): DEMO (padrao, sem backend) ou LIVE (logado numa API real).
 *
 * Armazenamento dos tokens (ver frontend/README.md): o access token fica so em memoria
 * (some ao recarregar e nao e alcancavel por outra aba); o refresh token fica no
 * sessionStorage, restrito a esta aba e apagado ao fecha-la, para a sessao sobreviver
 * a um recarregamento. A CSP estrita (script-src 'self') reduz o risco de XSS ler esse valor.
 */

export type Mode = 'DEMO' | 'LIVE';

export interface LiveIdentity {
  baseUrl: string;
  me: MeResponse;
}

export interface SessionState {
  mode: Mode;
  /** Perfil simulado no modo demonstracao. */
  demoRole: Role;
  live: LiveIdentity | null;
  /** Restaurando a sessao LIVE a partir do refresh token (ao recarregar a pagina). */
  restoring: boolean;
  /** Aviso a exibir uma vez (ex.: sessao expirada). */
  notice: string | null;
}

const API_URL_KEY = 'coopshield.apiUrl';
const DEMO_ROLE_KEY = 'coopshield.demoRole';
const LIVE_KEY = 'coopshield.live';

interface StoredLive {
  baseUrl: string;
  refreshToken: string;
  refreshTokenExpiresAt: string;
}

/** Usuario sintetico semeado no backend para cada perfil (synthetic-soc-analyst-01 etc.). */
export const syntheticUsername = (role: Role) => `synthetic-${role.toLowerCase().replace(/_/g, '-')}-01`;

const DEMO_ROLES: Role[] = ['SOC_ANALYST', 'SOC_MANAGER', 'EMPLOYEE', 'BRANCH_MANAGER', 'IT_ADMIN', 'AUDITOR'];

function safeStorage(kind: 'local' | 'session'): Storage | null {
  try {
    return kind === 'local' ? window.localStorage : window.sessionStorage;
  } catch {
    return null;
  }
}

function readDemoRole(): Role {
  const saved = safeStorage('local')?.getItem(DEMO_ROLE_KEY);
  return DEMO_ROLES.includes(saved as Role) ? (saved as Role) : 'SOC_MANAGER';
}

function readStoredLive(): StoredLive | null {
  const raw = safeStorage('session')?.getItem(LIVE_KEY);
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw) as StoredLive;
    if (typeof parsed.refreshToken !== 'string' || typeof parsed.baseUrl !== 'string') return null;
    if (new Date(parsed.refreshTokenExpiresAt).getTime() <= Date.now()) return null;
    return parsed;
  } catch {
    return null;
  }
}

let accessToken: string | null = null;
let stored: StoredLive | null = typeof window === 'undefined' ? null : readStoredLive();

let state: SessionState = {
  mode: 'DEMO',
  demoRole: typeof window === 'undefined' ? 'SOC_MANAGER' : readDemoRole(),
  live: null,
  restoring: stored !== null,
  notice: null,
};

const listeners = new Set<() => void>();
function setState(patch: Partial<SessionState>) {
  state = { ...state, ...patch };
  listeners.forEach((l) => l());
}

export const getSession = () => state;
export function subscribeSession(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}
export function useSession(): SessionState {
  return useSyncExternalStore(subscribeSession, getSession, getSession);
}

/** Perfil efetivo: o do usuario logado (LIVE) ou o simulado (DEMO). */
export const effectiveRole = (s: SessionState): Role => (s.mode === 'LIVE' && s.live ? s.live.me.role : s.demoRole);
export const effectiveUsername = (s: SessionState): string =>
  s.mode === 'LIVE' && s.live ? s.live.me.username : syntheticUsername(s.demoRole);

export function setDemoRole(role: Role) {
  safeStorage('local')?.setItem(DEMO_ROLE_KEY, role);
  setState({ demoRole: role });
}

export function dismissNotice() {
  setState({ notice: null });
}

/** URL da API sugerida na tela de login (valor salvo -> VITE_API_URL -> origem). */
export function initialApiUrl(): string {
  return resolveApiBaseUrl(safeStorage('local')?.getItem(API_URL_KEY) ?? null, import.meta.env.VITE_API_URL, window.location);
}

function storeTokens(baseUrl: string, tokens: TokenResponse) {
  accessToken = tokens.accessToken;
  stored = { baseUrl, refreshToken: tokens.refreshToken, refreshTokenExpiresAt: tokens.refreshTokenExpiresAt };
  safeStorage('session')?.setItem(LIVE_KEY, JSON.stringify(stored));
}

function clearTokens() {
  accessToken = null;
  stored = null;
  safeStorage('session')?.removeItem(LIVE_KEY);
}

let refreshing: Promise<boolean> | null = null;

/** Renovacao unica (single-flight): varias chamadas com 401 simultaneas compartilham a mesma troca. */
function refreshTokens(): Promise<boolean> {
  if (!stored) return Promise.resolve(false);
  const current = stored;
  refreshing ??= authApi
    .refresh(current.baseUrl, current.refreshToken)
    .then((tokens) => {
      storeTokens(current.baseUrl, tokens);
      return true;
    })
    .catch((error: unknown) => {
      if (error instanceof ApiError && (error.kind === 'unauthorized' || error.kind === 'bad_request')) return false;
      throw error;
    })
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

function expireSession() {
  if (state.mode !== 'LIVE') return;
  clearTokens();
  setState({ mode: 'DEMO', live: null, notice: 'Sua sessão expirou. Entre novamente para voltar ao modo ao vivo.' });
}

let client: ApiClient | null = null;

/** Cliente autenticado da sessao LIVE atual (null no modo demonstracao). */
export function liveClient(): ApiClient | null {
  if (state.mode !== 'LIVE' || !state.live) return null;
  if (!client || client.baseUrl !== state.live.baseUrl) {
    client = new ApiClient(state.live.baseUrl, {
      getAccessToken: () => accessToken,
      refresh: refreshTokens,
      onSessionExpired: expireSession,
    });
  }
  return client;
}

async function loadMe(baseUrl: string): Promise<MeResponse> {
  const probe = new ApiClient(baseUrl, { getAccessToken: () => accessToken, refresh: refreshTokens, onSessionExpired: () => undefined });
  return probe.get<MeResponse>('/api/v1/me');
}

/** Login real: troca credenciais por tokens, confirma a identidade em /me e entra no modo LIVE. */
export async function login(baseUrlInput: string, username: string, password: string): Promise<MeResponse> {
  const baseUrl = normalizeBaseUrl(baseUrlInput);
  if (baseUrl === null) throw new TypeError('URL da API inválida.');
  const tokens = await authApi.login(baseUrl, username, password);
  storeTokens(baseUrl, tokens);
  try {
    const me = await loadMe(baseUrl);
    safeStorage('local')?.setItem(API_URL_KEY, baseUrl);
    client = null;
    setState({ mode: 'LIVE', live: { baseUrl, me }, restoring: false, notice: null });
    return me;
  } catch (error) {
    clearTokens();
    throw error;
  }
}

/** Encerra a sessao LIVE (revoga o refresh token no backend, sem bloquear se ele estiver fora). */
export async function logout(): Promise<void> {
  const current = stored;
  clearTokens();
  client = null;
  setState({ mode: 'DEMO', live: null, notice: null });
  if (current) {
    try {
      await authApi.logout(current.baseUrl, current.refreshToken);
    } catch {
      // A sessao local ja foi encerrada; o refresh token expira sozinho no backend.
    }
  }
}

/** Ao carregar a pagina: tenta restaurar a sessao LIVE a partir do refresh token desta aba. */
async function restore() {
  if (!stored) return;
  const { baseUrl } = stored;
  try {
    if (!(await refreshTokens())) throw new Error('refresh');
    const me = await loadMe(baseUrl);
    setState({ mode: 'LIVE', live: { baseUrl, me }, restoring: false });
  } catch {
    clearTokens();
    setState({ restoring: false, notice: 'Não foi possível restaurar a sessão ao vivo; o site voltou ao modo demonstração.' });
  }
}

if (typeof window !== 'undefined' && stored) void restore();
