import { act, renderHook, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

type Session = typeof import('./session');

const TOKENS = {
  accessToken: 'access-1',
  accessTokenExpiresAt: '2099-01-01T00:00:00Z',
  refreshToken: 'refresh-1',
  refreshTokenExpiresAt: '2099-01-01T00:00:00Z',
};
const ME = { userId: '00000000-0000-4000-8000-000000000001', username: 'synthetic-soc-analyst-01', role: 'SOC_ANALYST' };

const json = (status: number, body?: unknown) =>
  new Response(body === undefined ? null : JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

/** Roteia as chamadas falsas por caminho. */
function api(routes: Record<string, (init: RequestInit) => Response | Promise<Response>>) {
  const fetchMock = vi.fn(async (url: string, init: RequestInit) => {
    const path = new URL(url, 'http://localhost').pathname;
    const handler = routes[path];
    if (!handler) throw new TypeError(`sem rota ${path}`);
    return handler(init);
  });
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

async function load(): Promise<Session> {
  vi.resetModules();
  return import('./session');
}

beforeEach(() => {
  window.sessionStorage.clear();
  window.localStorage.clear();
});
afterEach(() => {
  vi.unstubAllGlobals();
});

describe('sessao em modo demonstracao', () => {
  it('comeca em DEMO como gerente do SOC e troca o perfil simulado', async () => {
    const s = await load();
    expect(s.getSession()).toMatchObject({ mode: 'DEMO', demoRole: 'SOC_MANAGER', restoring: false, live: null });
    expect(s.effectiveRole(s.getSession())).toBe('SOC_MANAGER');
    expect(s.effectiveUsername(s.getSession())).toBe('synthetic-soc-manager-01');
    const listener = vi.fn();
    const unsubscribe = s.subscribeSession(listener);
    s.setDemoRole('AUDITOR');
    expect(listener).toHaveBeenCalled();
    unsubscribe();
    expect(window.localStorage.getItem('coopshield.demoRole')).toBe('AUDITOR');
    expect(s.liveClient()).toBeNull();
    expect((await load()).getSession().demoRole).toBe('AUDITOR');
  });

  it('ignora perfil salvo invalido', async () => {
    window.localStorage.setItem('coopshield.demoRole', 'ROOT');
    expect((await load()).getSession().demoRole).toBe('SOC_MANAGER');
  });

  it('gera o usuario sintetico de cada perfil', async () => {
    const s = await load();
    expect(s.syntheticUsername('BRANCH_MANAGER')).toBe('synthetic-branch-manager-01');
  });

  it('URL inicial da API vem do valor salvo', async () => {
    window.localStorage.setItem('coopshield.apiUrl', 'http://localhost:9090');
    expect((await load()).initialApiUrl()).toBe('http://localhost:9090');
  });

  it('useSession acompanha as mudancas', async () => {
    const s = await load();
    const { result } = renderHook(() => s.useSession());
    act(() => s.setDemoRole('IT_ADMIN'));
    expect(result.current.demoRole).toBe('IT_ADMIN');
  });
});

describe('login ao vivo', () => {
  it('entra, guarda so o refresh token na aba e usa o access token em memoria', async () => {
    const fetchMock = api({
      '/api/v1/auth/login': () => json(200, TOKENS),
      '/api/v1/me': () => json(200, ME),
      '/api/v1/soc/metrics': () => json(200, { activeAlerts: 1 }),
      '/api/v1/auth/logout': () => json(204),
    });
    const s = await load();
    await expect(s.login('http://localhost:8080/', 'synthetic-soc-analyst-01', 'x')).resolves.toEqual(ME);
    expect(s.getSession()).toMatchObject({ mode: 'LIVE', live: { baseUrl: 'http://localhost:8080', me: ME } });
    expect(s.effectiveRole(s.getSession())).toBe('SOC_ANALYST');
    expect(s.effectiveUsername(s.getSession())).toBe('synthetic-soc-analyst-01');
    const stored = JSON.parse(window.sessionStorage.getItem('coopshield.live') as string);
    expect(stored).toEqual({ baseUrl: 'http://localhost:8080', refreshToken: 'refresh-1', refreshTokenExpiresAt: TOKENS.refreshTokenExpiresAt });
    expect(JSON.stringify(window.sessionStorage)).not.toContain('access-1');
    expect(window.localStorage.getItem('coopshield.apiUrl')).toBe('http://localhost:8080');

    const client = s.liveClient();
    expect(client).toBe(s.liveClient());
    await client!.get('/api/v1/soc/metrics');
    const headers = (fetchMock.mock.calls.at(-1) as unknown as [string, RequestInit])[1].headers as Record<string, string>;
    expect(headers.Authorization).toBe('Bearer access-1');

    await s.logout();
    expect(s.getSession().mode).toBe('DEMO');
    expect(window.sessionStorage.getItem('coopshield.live')).toBeNull();
    expect(fetchMock.mock.calls.some((c) => String(c[0]).endsWith('/api/v1/auth/logout'))).toBe(true);
  });

  it('rejeita URL invalida e credenciais erradas', async () => {
    api({ '/api/v1/auth/login': () => json(401, { error: 'invalid_credentials' }) });
    const s = await load();
    await expect(s.login('ftp://x', 'u', 'p')).rejects.toBeInstanceOf(TypeError);
    await expect(s.login('', 'u', 'p')).rejects.toMatchObject({ kind: 'unauthorized' });
    expect(s.getSession().mode).toBe('DEMO');
  });

  it('desfaz o login se /me falhar', async () => {
    api({ '/api/v1/auth/login': () => json(200, TOKENS), '/api/v1/me': () => json(500, {}) });
    const s = await load();
    await expect(s.login('', 'u', 'p')).rejects.toMatchObject({ kind: 'server' });
    expect(window.sessionStorage.getItem('coopshield.live')).toBeNull();
  });

  it('logout nao depende do backend estar no ar', async () => {
    api({ '/api/v1/auth/login': () => json(200, TOKENS), '/api/v1/me': () => json(200, ME), '/api/v1/auth/logout': () => Promise.reject(new TypeError('offline')) });
    const s = await load();
    await s.login('', 'u', 'p');
    await expect(s.logout()).resolves.toBeUndefined();
    await expect(s.logout()).resolves.toBeUndefined();
  });

  it('renova o token em 401 e encerra a sessao quando a renovacao falha', async () => {
    let metricsCalls = 0;
    let refreshOk = true;
    api({
      '/api/v1/auth/login': () => json(200, TOKENS),
      '/api/v1/me': () => json(200, ME),
      '/api/v1/auth/refresh': () => (refreshOk ? json(200, { ...TOKENS, accessToken: 'access-2', refreshToken: 'refresh-2' }) : json(401, {})),
      '/api/v1/soc/metrics': (init) => {
        metricsCalls++;
        const auth = (init.headers as Record<string, string>).Authorization;
        return auth === 'Bearer access-2' ? json(200, { ok: true }) : json(401, {});
      },
    });
    const s = await load();
    await s.login('', 'u', 'p');
    await expect(s.liveClient()!.get('/api/v1/soc/metrics')).resolves.toEqual({ ok: true });
    expect(metricsCalls).toBe(2);
    expect(JSON.parse(window.sessionStorage.getItem('coopshield.live') as string).refreshToken).toBe('refresh-2');

    refreshOk = false;
    await s.logout();
    await s.login('', 'u', 'p');
    await expect(s.liveClient()!.get('/api/v1/soc/metrics')).rejects.toMatchObject({ kind: 'unauthorized' });
    expect(s.getSession()).toMatchObject({ mode: 'DEMO', notice: expect.stringContaining('expirou') });
    s.dismissNotice();
    expect(s.getSession().notice).toBeNull();
  });

  it('falha inesperada na renovacao tambem encerra a sessao', async () => {
    api({
      '/api/v1/auth/login': () => json(200, TOKENS),
      '/api/v1/me': () => json(200, ME),
      '/api/v1/auth/refresh': () => json(503, {}),
      '/api/v1/soc/metrics': () => json(401, {}),
    });
    const s = await load();
    await s.login('', 'u', 'p');
    await expect(s.liveClient()!.get('/api/v1/soc/metrics')).rejects.toMatchObject({ kind: 'unauthorized' });
    expect(s.getSession().mode).toBe('DEMO');
  });
});

describe('restauracao ao recarregar a pagina', () => {
  const store = (expiresAt = '2099-01-01T00:00:00Z') =>
    window.sessionStorage.setItem('coopshield.live', JSON.stringify({ baseUrl: 'http://localhost:8080', refreshToken: 'r', refreshTokenExpiresAt: expiresAt }));

  it('troca o refresh token salvo e volta ao modo ao vivo', async () => {
    store();
    api({ '/api/v1/auth/refresh': () => json(200, TOKENS), '/api/v1/me': () => json(200, ME) });
    const s = await load();
    expect(s.getSession().restoring).toBe(true);
    await waitFor(() => expect(s.getSession().mode).toBe('LIVE'));
    expect(s.getSession().restoring).toBe(false);
  });

  it('cai para a demonstracao com aviso se o token foi revogado', async () => {
    store();
    api({ '/api/v1/auth/refresh': () => json(401, {}) });
    const s = await load();
    await waitFor(() => expect(s.getSession().restoring).toBe(false));
    expect(s.getSession()).toMatchObject({ mode: 'DEMO', notice: expect.stringContaining('restaurar') });
    expect(window.sessionStorage.getItem('coopshield.live')).toBeNull();
  });

  it('ignora sessoes expiradas ou corrompidas', async () => {
    store('2000-01-01T00:00:00Z');
    expect((await load()).getSession().restoring).toBe(false);
    window.sessionStorage.setItem('coopshield.live', '{x');
    expect((await load()).getSession().restoring).toBe(false);
    window.sessionStorage.setItem('coopshield.live', JSON.stringify({ baseUrl: 1 }));
    expect((await load()).getSession().restoring).toBe(false);
  });

  it('funciona sem armazenamento disponivel', async () => {
    const original = Object.getOwnPropertyDescriptor(window, 'localStorage');
    Object.defineProperty(window, 'localStorage', {
      configurable: true,
      get() {
        throw new Error('bloqueado');
      },
    });
    try {
      const s = await load();
      expect(s.getSession().demoRole).toBe('SOC_MANAGER');
      expect(() => s.setDemoRole('AUDITOR')).not.toThrow();
    } finally {
      if (original) Object.defineProperty(window, 'localStorage', original);
    }
  });
});
