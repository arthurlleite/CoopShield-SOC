import { renderHook, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import sample from '../../public/data/log-audit-report.json';
import { REPORT_HTML_URL, REPORT_URL, useReport } from './report';

describe('useReport', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('expoe a mensagem de erro HTTP e permite nova tentativa', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: false, status: 503 });
    vi.stubGlobal('fetch', fetchMock);
    const failed = renderHook(() => useReport());
    expect(failed.result.current).toEqual({ status: 'loading' });
    await waitFor(() => expect(failed.result.current).toEqual({ status: 'error', message: 'HTTP 503' }));

    fetchMock.mockResolvedValue({ ok: true, json: () => Promise.resolve(sample) });
    const loaded = renderHook(() => useReport());
    await waitFor(() => expect(loaded.result.current.status).toBe('ready'));
    expect(fetchMock).toHaveBeenLastCalledWith(REPORT_URL);
  });

  it('converte falha de rede sem Error em mensagem legivel', async () => {
    vi.resetModules();
    const { useReport: freshUseReport } = await import('./report');
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue('offline'));
    const { result } = renderHook(() => freshUseReport());
    await waitFor(() => expect(result.current).toEqual({ status: 'error', message: 'offline' }));
  });

  it('aponta para os arquivos publicados junto com o site', () => {
    expect(REPORT_URL).toMatch(/data\/log-audit-report\.json$/);
    expect(REPORT_HTML_URL).toMatch(/samples\/log-audit-report\.html$/);
  });
});
