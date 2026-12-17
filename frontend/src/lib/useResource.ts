import { useCallback, useEffect, useRef, useState } from 'react';
import { ApiError } from './api/client';

export type Resource<T> =
  | { status: 'loading'; data: null; error: null }
  | { status: 'error'; data: T | null; error: ApiError }
  | { status: 'ready'; data: T; error: null };

/** Normaliza qualquer falha em ApiError (erros inesperados viram "server"). */
export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error;
  return new ApiError('server', 0, '—', { message: error instanceof Error ? error.message : String(error) });
}

/**
 * Carrega um recurso do gateway, com recarga manual e atualizacao periodica opcional
 * (pausada com a aba em segundo plano). Mantem os dados anteriores durante a recarga,
 * entao a tela nao pisca a cada ciclo.
 */
export function useResource<T>(load: () => Promise<T>, deps: unknown[], options: { pollMs?: number } = {}) {
  const [state, setState] = useState<Resource<T>>({ status: 'loading', data: null, error: null });
  const [refreshing, setRefreshing] = useState(false);
  const loadRef = useRef(load);
  // A ref acompanha a ultima funcao de carga sem reexecutar o efeito de busca.
  useEffect(() => {
    loadRef.current = load;
  });
  const generation = useRef(0);

  const run = useCallback(async (initial: boolean) => {
    const current = ++generation.current;
    if (initial) setState({ status: 'loading', data: null, error: null });
    else setRefreshing(true);
    try {
      const data = await loadRef.current();
      if (current === generation.current) setState({ status: 'ready', data, error: null });
    } catch (error) {
      if (current === generation.current) setState((prev) => ({ status: 'error', data: prev.data, error: toApiError(error) }));
    } finally {
      if (current === generation.current) setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    // oxlint-disable-next-line react/set-state-in-effect -- busca de dados: o estado de carregamento acompanha a requisicao
    void run(true);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  useEffect(() => {
    if (!options.pollMs) return;
    const timer = window.setInterval(() => {
      if (document.visibilityState === 'visible') void run(false);
    }, options.pollMs);
    return () => window.clearInterval(timer);
  }, [options.pollMs, run]);

  const reload = useCallback(() => run(false), [run]);
  return { ...state, refreshing, reload, setData: (data: T) => setState({ status: 'ready', data, error: null }) };
}
