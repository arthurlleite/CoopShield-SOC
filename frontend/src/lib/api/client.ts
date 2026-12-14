import type { ApiErrorBody, TokenResponse } from './types';

/** Categoria do erro, derivada do status HTTP (ou da falha de rede). */
export type ApiErrorKind =
  | 'bad_request'
  | 'unauthorized'
  | 'forbidden'
  | 'not_found'
  | 'conflict'
  | 'rate_limited'
  | 'server'
  | 'network'
  | 'timeout';

/** Erro tipado de qualquer chamada a API (ou ao motor de demonstracao, que o imita). */
export class ApiError extends Error {
  readonly kind: ApiErrorKind;
  readonly status: number;
  readonly code: string | null;
  readonly correlationId: string;
  readonly detail: string | null;
  readonly violations: string[];
  readonly requestId: string | null;

  constructor(kind: ApiErrorKind, status: number, correlationId: string, body: ApiErrorBody | null = null) {
    super(messageFor(kind));
    this.name = 'ApiError';
    this.kind = kind;
    this.status = status;
    this.correlationId = correlationId;
    this.code = body?.error ?? null;
    this.detail = body?.message ?? null;
    this.violations = body?.violations ?? [];
    this.requestId = body?.requestId ?? null;
  }
}

export function errorKindForStatus(status: number): ApiErrorKind {
  if (status === 401) return 'unauthorized';
  if (status === 403) return 'forbidden';
  if (status === 404) return 'not_found';
  if (status === 409) return 'conflict';
  if (status === 429) return 'rate_limited';
  if (status >= 400 && status < 500) return 'bad_request';
  return 'server';
}

/** Mensagem generica (sem enumerar usuarios nem recursos) para cada categoria. */
export function messageFor(kind: ApiErrorKind): string {
  switch (kind) {
    case 'bad_request':
      return 'A requisição não passou na validação.';
    case 'unauthorized':
      return 'Sessão expirada ou credenciais inválidas.';
    case 'forbidden':
      return 'Seu perfil não tem permissão para esta ação.';
    case 'not_found':
      return 'Recurso não encontrado.';
    case 'conflict':
      return 'A operação conflita com o estado atual do registro.';
    case 'rate_limited':
      return 'Limite de solicitações atingido. Tente novamente mais tarde.';
    case 'server':
      return 'A API respondeu com um erro interno.';
    case 'network':
      return 'Não foi possível conectar à API. Verifique se o backend está no ar e se esta origem está liberada no CORS.';
    case 'timeout':
      return 'A API não respondeu a tempo.';
  }
}

/** UUID v4 a partir de 16 bytes aleatorios (puro: os bytes vem de fora). */
export function uuidFromBytes(bytes: Uint8Array): string {
  const b = Array.from(bytes.slice(0, 16));
  b[6] = (b[6] & 0x0f) | 0x40;
  b[8] = (b[8] & 0x3f) | 0x80;
  const hex = b.map((x) => x.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20, 32)}`;
}

/** crypto.randomUUID so existe em contexto seguro; fora dele (http em outra maquina) gera pelo getRandomValues. */
export function newCorrelationId(): string {
  if (typeof crypto.randomUUID === 'function') return crypto.randomUUID();
  return uuidFromBytes(crypto.getRandomValues(new Uint8Array(16)));
}

export const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Normaliza a URL base da API digitada pelo usuario. Vazio = mesma origem.
 * Aceita apenas http(s), sem credenciais, query ou fragmento; remove a barra final.
 * Retorna null se invalida.
 */
export function normalizeBaseUrl(input: string): string | null {
  const value = input.trim();
  if (value === '') return '';
  let url: URL;
  try {
    url = new URL(value);
  } catch {
    return null;
  }
  if (url.protocol !== 'http:' && url.protocol !== 'https:') return null;
  if (url.username || url.password || url.search || url.hash) return null;
  return `${url.origin}${url.pathname}`.replace(/\/+$/, '');
}

/**
 * Sugestao de URL da API para a tela de login: no GitHub Pages e no servidor de
 * desenvolvimento/preview do Vite, o backend local; servido pelo nginx do compose,
 * a mesma origem (o nginx faz proxy de /api/).
 */
export function suggestedApiUrl(loc: { hostname: string; port: string }): string {
  if (loc.hostname.endsWith('github.io')) return 'http://localhost:8080';
  if (['5173', '4173', '4180'].includes(loc.port)) return 'http://localhost:8080';
  return '';
}

/** Precedencia: valor salvo pelo usuario -> VITE_API_URL -> sugestao pela origem. */
export function resolveApiBaseUrl(saved: string | null, env: string | undefined, loc: { hostname: string; port: string }): string {
  for (const candidate of [saved, env]) {
    if (candidate != null) {
      const normalized = normalizeBaseUrl(candidate);
      if (normalized !== null && (normalized !== '' || candidate === '')) return normalized;
    }
  }
  return suggestedApiUrl(loc);
}

/** Rotulo legivel da API conectada ("mesma origem" quando vazio). */
export const describeBaseUrl = (baseUrl: string) => baseUrl || 'mesma origem';

export interface TokenHooks {
  getAccessToken(): string | null;
  /** Troca o refresh token por um novo par; retorna false se nao houver sessao a renovar. */
  refresh(): Promise<boolean>;
  /** Chamado quando a renovacao falha: a sessao terminou. */
  onSessionExpired(): void;
}

export interface RequestOptions {
  body?: unknown;
  auth?: boolean;
  timeoutMs?: number;
  signal?: AbortSignal;
}

const DEFAULT_TIMEOUT_MS = 15_000;

/** Cliente HTTP JSON da API: Bearer, X-Correlation-Id, timeout e uma unica renovacao em 401. */
export class ApiClient {
  readonly baseUrl: string;
  private readonly hooks: TokenHooks | null;

  constructor(baseUrl: string, hooks: TokenHooks | null) {
    this.baseUrl = baseUrl;
    this.hooks = hooks;
  }

  get<T>(path: string, options: RequestOptions = {}) {
    return this.request<T>('GET', path, options);
  }
  post<T>(path: string, body?: unknown, options: RequestOptions = {}) {
    return this.request<T>('POST', path, { ...options, body });
  }
  put<T>(path: string, body?: unknown, options: RequestOptions = {}) {
    return this.request<T>('PUT', path, { ...options, body });
  }

  async request<T>(method: string, path: string, options: RequestOptions = {}): Promise<T> {
    const auth = options.auth ?? true;
    try {
      return await this.send<T>(method, path, options, auth);
    } catch (error) {
      if (!(error instanceof ApiError) || error.kind !== 'unauthorized' || !auth || !this.hooks) throw error;
      let renewed = false;
      try {
        renewed = await this.hooks.refresh();
      } catch {
        renewed = false;
      }
      if (!renewed) {
        this.hooks.onSessionExpired();
        throw error;
      }
      try {
        return await this.send<T>(method, path, options, auth);
      } catch (retryError) {
        if (retryError instanceof ApiError && retryError.kind === 'unauthorized') this.hooks.onSessionExpired();
        throw retryError;
      }
    }
  }

  private async send<T>(method: string, path: string, options: RequestOptions, auth: boolean): Promise<T> {
    const correlationId = newCorrelationId();
    const headers: Record<string, string> = { Accept: 'application/json', 'X-Correlation-Id': correlationId };
    if (options.body !== undefined) headers['Content-Type'] = 'application/json';
    const token = auth ? this.hooks?.getAccessToken() : null;
    if (token) headers.Authorization = `Bearer ${token}`;

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort('timeout'), options.timeoutMs ?? DEFAULT_TIMEOUT_MS);
    const onAbort = () => controller.abort('aborted');
    options.signal?.addEventListener('abort', onAbort, { once: true });

    let response: Response;
    try {
      response = await fetch(`${this.baseUrl}${path}`, {
        method,
        headers,
        body: options.body === undefined ? undefined : JSON.stringify(options.body),
        signal: controller.signal,
        cache: 'no-store',
        credentials: 'omit',
        referrerPolicy: 'no-referrer',
      });
    } catch (error) {
      if (options.signal?.aborted) throw error;
      throw new ApiError(controller.signal.aborted ? 'timeout' : 'network', 0, correlationId);
    } finally {
      clearTimeout(timer);
      options.signal?.removeEventListener('abort', onAbort);
    }

    const echoed = response.headers.get('X-Correlation-Id') ?? correlationId;
    if (!response.ok) {
      let body: ApiErrorBody | null = null;
      try {
        body = (await response.json()) as ApiErrorBody;
      } catch {
        body = null;
      }
      throw new ApiError(errorKindForStatus(response.status), response.status, echoed, body);
    }
    if (response.status === 204) return undefined as T;
    const text = await response.text();
    return (text ? JSON.parse(text) : undefined) as T;
  }
}

/** Chamadas de autenticacao (sem Bearer, sem renovacao automatica). */
export const authApi = {
  login: (baseUrl: string, username: string, password: string) =>
    new ApiClient(baseUrl, null).post<TokenResponse>('/api/v1/auth/login', { username, password }, { auth: false }),
  refresh: (baseUrl: string, refreshToken: string) =>
    new ApiClient(baseUrl, null).post<TokenResponse>('/api/v1/auth/refresh', { refreshToken }, { auth: false }),
  logout: (baseUrl: string, refreshToken: string) =>
    new ApiClient(baseUrl, null).post<void>('/api/v1/auth/logout', { refreshToken }, { auth: false, timeoutMs: 5000 }),
};
