import { act, renderHook, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from './api/client';
import { toApiError, useResource } from './useResource';

afterEach(() => {
  vi.useRealTimers();
});

describe('toApiError', () => {
  it('mantem ApiError e embrulha o resto', () => {
    const original = new ApiError('conflict', 409, 'c');
    expect(toApiError(original)).toBe(original);
    expect(toApiError(new Error('boom'))).toMatchObject({ kind: 'server', detail: 'boom' });
    expect(toApiError('texto')).toMatchObject({ kind: 'server', detail: 'texto' });
  });
});

describe('useResource', () => {
  it('carrega, recarrega sem perder os dados e aceita dados locais', async () => {
    let n = 0;
    const { result } = renderHook(() => useResource(async () => ++n, []));
    expect(result.current.status).toBe('loading');
    await waitFor(() => expect(result.current.status).toBe('ready'));
    expect(result.current.data).toBe(1);
    await act(() => result.current.reload());
    expect(result.current.data).toBe(2);
    expect(result.current.refreshing).toBe(false);
    act(() => result.current.setData(42));
    expect(result.current.data).toBe(42);
  });

  it('erro na primeira carga e erro mantendo os dados anteriores', async () => {
    let fail = true;
    const { result } = renderHook(() =>
      useResource(async () => {
        if (fail) throw new ApiError('not_found', 404, 'c1');
        return 'ok';
      }, []),
    );
    await waitFor(() => expect(result.current.status).toBe('error'));
    expect(result.current.error?.kind).toBe('not_found');
    expect(result.current.data).toBeNull();
    fail = false;
    await act(() => result.current.reload());
    expect(result.current.data).toBe('ok');
    fail = true;
    await act(() => result.current.reload());
    expect(result.current.status).toBe('error');
    expect(result.current.data).toBe('ok');
  });

  it('recarrega quando as dependencias mudam e descarta respostas antigas', async () => {
    const resolvers: ((v: string) => void)[] = [];
    const { result, rerender } = renderHook(({ key }) => useResource(() => new Promise<string>((r) => resolvers.push(r)), [key]), { initialProps: { key: 'a' } });
    rerender({ key: 'b' });
    await act(async () => {
      resolvers[1]('b');
    });
    await act(async () => {
      resolvers[0]('a');
    });
    expect(result.current.data).toBe('b');
  });

  it('atualiza periodicamente so com a aba visivel', async () => {
    vi.useFakeTimers();
    const load = vi.fn(async () => 'x');
    renderHook(() => useResource(load, [], { pollMs: 1000 }));
    await act(async () => {
      await vi.advanceTimersByTimeAsync(3100);
    });
    expect(load.mock.calls.length).toBe(4);
    const visibility = vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden');
    await act(async () => {
      await vi.advanceTimersByTimeAsync(3000);
    });
    expect(load.mock.calls.length).toBe(4);
    visibility.mockRestore();
  });
});
