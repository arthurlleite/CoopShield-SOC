import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  ApiClient,
  ApiError,
  authApi,
  describeBaseUrl,
  errorKindForStatus,
  messageFor,
  newCorrelationId,
  normalizeBaseUrl,
  resolveApiBaseUrl,
  suggestedApiUrl,
  UUID_RE,
  uuidFromBytes,
  type ApiErrorKind,
  type TokenHooks,
} from './client';
import { ALERT_STATUSES, INCIDENT_STATUSES, RESPONSE_PHASES, ROLES, SEVERITIES } from './types';

const json = (status: number, body: unknown, headers: Record<string, string> = {}) =>
  new Response(body === undefined ? null : JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json', ...headers } });

afterEach(() => {
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

describe('tipos da API', () => {
  it('expoe os enums na ordem do backend', () => {
    expect(ROLES).toHaveLength(6);
    expect(SEVERITIES[0]).toBe('CRITICAL');
    expect(ALERT_STATUSES).toEqual(['NEW', 'ACKNOWLEDGED', 'IN_TRIAGE', 'ESCALATED', 'RESOLVED', 'FALSE_POSITIVE']);
    expect(INCIDENT_STATUSES.at(-1)).toBe('CLOSED');
    expect(RESPONSE_PHASES).toContain('POST_INCIDENT');
  });
});

describe('classificacao de erros', () => {
  it.each([
    [401, 'unauthorized'],
    [403, 'forbidden'],
    [404, 'not_found'],
    [409, 'conflict'],
    [429, 'rate_limited'],
    [400, 'bad_request'],
    [422, 'bad_request'],
    [500, 'server'],
    [503, 'server'],
  ])('HTTP %i -> %s', (status, kind) => {
    expect(errorKindForStatus(status)).toBe(kind);
  });

  it('tem mensagem generica para cada categoria', () => {
    const kinds: ApiErrorKind[] = ['bad_request', 'unauthorized', 'forbidden', 'not_found', 'conflict', 'rate_limited', 'server', 'network', 'timeout'];
    const messages = kinds.map(messageFor);
    expect(new Set(messages).size).toBe(kinds.length);
    messages.forEach((m) => expect(m.length).toBeGreaterThan(10));
  });

  it('ApiError guarda o corpo do erro e o correlation id', () => {
    const error = new ApiError('conflict', 409, 'cid', { error: 'illegal_transition', message: 'nao pode', violations: ['x'], requestId: 'r1' });
    expect(error).toBeInstanceOf(Error);
    expect(error.name).toBe('ApiError');
    expect(error.message).toBe(messageFor('conflict'));
    expect([error.code, error.detail, error.violations, error.requestId, error.correlationId]).toEqual(['illegal_transition', 'nao pode', ['x'], 'r1', 'cid']);
    const bare = new ApiError('network', 0, 'c2');
    expect([bare.code, bare.detail, bare.violations, bare.requestId]).toEqual([null, null, [], null]);
  });
});

describe('identificadores', () => {
  it('monta um UUID v4 valido a partir de bytes', () => {
    const id = uuidFromBytes(new Uint8Array(16).fill(255));
    expect(id).toMatch(UUID_RE);
    expect(id[14]).toBe('4');
    expect('89ab').toContain(id[19]);
  });

  it('usa crypto.randomUUID e cai no getRandomValues fora de contexto seguro', () => {
    expect(newCorrelationId()).toMatch(UUID_RE);
    vi.stubGlobal('crypto', { getRandomValues: (b: Uint8Array) => b.fill(7) });
    expect(newCorrelationId()).toMatch(UUID_RE);
  });
});

describe('URL da API', () => {
  it.each([
    ['', ''],
    ['  ', ''],
    ['http://localhost:8080/', 'http://localhost:8080'],
    ['https://api.example.com/base//', 'https://api.example.com/base'],
    ['ftp://host', null],
    ['nao e url', null],
    ['http://user:pass@host', null],
    ['http://host/?q=1', null],
    ['http://host/#x', null],
  ])('normaliza %j', (input, expected) => {
    expect(normalizeBaseUrl(input)).toBe(expected);
  });

  it('sugere o backend local no Pages e no Vite, e a mesma origem no nginx', () => {
    expect(suggestedApiUrl({ hostname: 'arthurlleite.github.io', port: '' })).toBe('http://localhost:8080');
    expect(suggestedApiUrl({ hostname: 'localhost', port: '5173' })).toBe('http://localhost:8080');
    expect(suggestedApiUrl({ hostname: 'localhost', port: '8081' })).toBe('');
  });

  it('respeita a precedencia salvo -> VITE_API_URL -> origem', () => {
    const loc = { hostname: 'localhost', port: '8081' };
    expect(resolveApiBaseUrl('http://a:1/', 'http://b:2', loc)).toBe('http://a:1');
    expect(resolveApiBaseUrl('', 'http://b:2', loc)).toBe('');
    expect(resolveApiBaseUrl('lixo', 'http://b:2', loc)).toBe('http://b:2');
    expect(resolveApiBaseUrl(null, undefined, { hostname: 'x.github.io', port: '' })).toBe('http://localhost:8080');
    expect(resolveApiBaseUrl('   ', undefined, loc)).toBe('');
  });

  it('descreve a mesma origem', () => {
    expect(describeBaseUrl('')).toBe('mesma origem');
    expect(describeBaseUrl('http://x')).toBe('http://x');
  });
});

function hooks(overrides: Partial<TokenHooks> = {}): TokenHooks {
  return { getAccessToken: () => 'tok', refresh: vi.fn(async () => true), onSessionExpired: vi.fn(), ...overrides };
}

describe('ApiClient', () => {
  it('envia JSON com Bearer e X-Correlation-Id e devolve o corpo', async () => {
    const fetchMock = vi.fn(async () => json(200, { ok: 1 }));
    vi.stubGlobal('fetch', fetchMock);
    const client = new ApiClient('http://api', hooks());
    await expect(client.post('/x', { a: 1 })).resolves.toEqual({ ok: 1 });
    const [url, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
    const headers = init.headers as Record<string, string>;
    expect(url).toBe('http://api/x');
    expect(headers.Authorization).toBe('Bearer tok');
    expect(headers['Content-Type']).toBe('application/json');
    expect(headers['X-Correlation-Id']).toMatch(UUID_RE);
    expect(init.body).toBe('{"a":1}');
    expect(init.credentials).toBe('omit');
  });

  it('GET e PUT sem token quando nao ha sessao, 204 e corpo vazio', async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(new Response(null, { status: 204 })).mockResolvedValueOnce(new Response('', { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);
    const client = new ApiClient('', hooks({ getAccessToken: () => null }));
    await expect(client.get('/a')).resolves.toBeUndefined();
    await expect(client.put('/b')).resolves.toBeUndefined();
    const headers = (fetchMock.mock.calls[0][1] as RequestInit).headers as Record<string, string>;
    expect(headers.Authorization).toBeUndefined();
  });

  it('erro HTTP vira ApiError com o correlation id ecoado pelo servidor', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => json(409, { error: 'illegal_transition', message: 'Transition X' }, { 'X-Correlation-Id': 'srv-id' })));
    const error = (await new ApiClient('', null).get('/x').catch((e: unknown) => e)) as ApiError;
    expect(error.kind).toBe('conflict');
    expect(error.correlationId).toBe('srv-id');
    expect(error.detail).toBe('Transition X');
  });

  it('erro sem corpo JSON', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response('<html>', { status: 500 })));
    const error = (await new ApiClient('', null).get('/x').catch((e: unknown) => e)) as ApiError;
    expect(error.kind).toBe('server');
    expect(error.detail).toBeNull();
  });

  it('falha de rede e timeout', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => Promise.reject(new TypeError('Failed to fetch'))));
    await expect(new ApiClient('', null).get('/x')).rejects.toMatchObject({ kind: 'network', status: 0 });

    vi.stubGlobal(
      'fetch',
      vi.fn(
        (_url: string, init: RequestInit) =>
          new Promise((_resolve, reject) => init.signal?.addEventListener('abort', () => reject(new DOMException('aborted', 'AbortError')))),
      ),
    );
    await expect(new ApiClient('', null).get('/x', { timeoutMs: 5 })).rejects.toMatchObject({ kind: 'timeout' });
  });

  it('cancelamento externo propaga o erro original', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(
        (_url: string, init: RequestInit) =>
          new Promise((_resolve, reject) => init.signal?.addEventListener('abort', () => reject(new DOMException('aborted', 'AbortError')))),
      ),
    );
    const controller = new AbortController();
    const pending = new ApiClient('', null).get('/x', { signal: controller.signal });
    controller.abort();
    await expect(pending).rejects.toBeInstanceOf(DOMException);
  });

  it('renova uma vez em 401 e repete a chamada', async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(json(401, { error: 'x' })).mockResolvedValueOnce(json(200, { ok: true }));
    vi.stubGlobal('fetch', fetchMock);
    const h = hooks();
    await expect(new ApiClient('', h).get('/x')).resolves.toEqual({ ok: true });
    expect(h.refresh).toHaveBeenCalledTimes(1);
    expect(h.onSessionExpired).not.toHaveBeenCalled();
  });

  it('encerra a sessao quando a renovacao falha, lanca ou o novo token tambem e recusado', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => json(401, {})));
    const noRefresh = hooks({ refresh: vi.fn(async () => false) });
    await expect(new ApiClient('', noRefresh).get('/x')).rejects.toMatchObject({ kind: 'unauthorized' });
    expect(noRefresh.onSessionExpired).toHaveBeenCalledTimes(1);

    const throwing = hooks({ refresh: vi.fn(async () => Promise.reject(new Error('rede'))) });
    await expect(new ApiClient('', throwing).get('/x')).rejects.toMatchObject({ kind: 'unauthorized' });
    expect(throwing.onSessionExpired).toHaveBeenCalledTimes(1);

    const retry = hooks();
    await expect(new ApiClient('', retry).get('/x')).rejects.toMatchObject({ kind: 'unauthorized' });
    expect(retry.onSessionExpired).toHaveBeenCalledTimes(1);
  });

  it('nao renova em erros que nao sao 401, sem hooks ou com auth desligada', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => json(401, {})));
    const h = hooks();
    await expect(new ApiClient('', h).get('/x', { auth: false })).rejects.toMatchObject({ kind: 'unauthorized' });
    await expect(new ApiClient('', null).get('/x')).rejects.toMatchObject({ kind: 'unauthorized' });
    expect(h.refresh).not.toHaveBeenCalled();

    vi.stubGlobal('fetch', vi.fn(async () => json(200, {})).mockResolvedValueOnce(json(401, {})));
    const other = hooks();
    vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(json(401, {})).mockResolvedValueOnce(json(500, {})));
    await expect(new ApiClient('', other).get('/x')).rejects.toMatchObject({ kind: 'server' });
    expect(other.onSessionExpired).not.toHaveBeenCalled();
  });

  it('authApi chama login, refresh e logout sem Bearer', async () => {
    const fetchMock = vi.fn(async () => json(200, { accessToken: 'a' }));
    vi.stubGlobal('fetch', fetchMock);
    await authApi.login('http://h', 'u', 'p');
    await authApi.refresh('http://h', 'r');
    await authApi.logout('http://h', 'r');
    const urls = fetchMock.mock.calls.map((c) => (c as unknown as [string])[0]);
    expect(urls).toEqual(['http://h/api/v1/auth/login', 'http://h/api/v1/auth/refresh', 'http://h/api/v1/auth/logout']);
    const headers = (fetchMock.mock.calls[0] as unknown as [string, RequestInit])[1].headers as Record<string, string>;
    expect(headers.Authorization).toBeUndefined();
  });
});
