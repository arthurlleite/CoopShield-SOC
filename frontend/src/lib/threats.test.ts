import { act, renderHook, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { threatsToGlobe, timeAgo, useThreatIntel, type ThreatIntel } from './threats';

const br = { code: 'BR', name: 'Brasil', lat: -14.2, lon: -51.9 };
const us = { code: 'US', name: 'Estados Unidos', lat: 39.9, lon: -98.8 };
const de = { code: 'DE', name: 'Alemanha', lat: 51.2, lon: 10.4 };

function intel(partial: Partial<ThreatIntel> = {}): ThreatIntel {
  return { generatedAt: '2026-12-14T12:00:00Z', sources: [], arcs: [], origins: [], categories: [], ports: [], window: null, ...partial };
}

describe('threatsToGlobe', () => {
  it('normaliza o peso dos arcos pelo maior percentual, com piso visivel', () => {
    const data = threatsToGlobe(
      intel({
        arcs: [
          { from: us, to: br, share: 20 },
          { from: de, to: br, share: 10 },
          { from: br, to: us, share: 1 },
        ],
      }),
    );
    expect(data.arcs.map((a) => a.weight)).toEqual([1, 0.5, 0.15]);
    expect(data.arcs[0]).toMatchObject({ id: 'US-BR-0', tone: 'live', from: us, to: br });
    expect(data.spin).toBe(true);
    expect(data.showHq).toBe(false);
  });

  it('usa escala logaritmica nas colunas e limita a 40 arcos e 40 paises', () => {
    const origins = Array.from({ length: 50 }, (_, i) => ({ ...us, code: `C${i}`, attacks: i === 0 ? 9999 : 9, byCategory: {} }));
    const arcs = Array.from({ length: 50 }, () => ({ from: us, to: br, share: 2 }));
    const data = threatsToGlobe(intel({ origins, arcs }));
    expect(data.arcs).toHaveLength(40);
    expect(data.hotspots).toHaveLength(40);
    expect(data.hotspots[0].intensity).toBeCloseTo(1, 5);
    expect(data.hotspots[1].intensity).toBeCloseTo(0.25, 5);
  });

  it('aguenta snapshot vazio', () => {
    expect(threatsToGlobe(intel())).toMatchObject({ arcs: [], hotspots: [] });
  });

  it('nao deixa coluna sumir para paises com poucos ataques', () => {
    const data = threatsToGlobe(intel({ origins: [{ ...us, attacks: 100000, byCategory: {} }, { ...de, attacks: 0, byCategory: {} }] }));
    expect(data.hotspots[1].intensity).toBe(0.08);
  });
});

describe('timeAgo', () => {
  const now = Date.parse('2026-12-14T12:00:00Z');

  it('descreve o tempo decorrido em portugues', () => {
    expect(timeAgo('2026-12-14T11:59:50Z', now)).toBe('agora');
    expect(timeAgo('2026-12-14T11:48:00Z', now)).toBe('há 12 min');
    expect(timeAgo('2026-12-14T09:00:00Z', now)).toBe('há 3 h');
    expect(timeAgo('2026-12-10T12:00:00Z', now)).toBe('há 4 dias');
  });

  it('trata horario no futuro (relogio adiantado) como agora', () => {
    expect(timeAgo('2026-12-14T12:05:00Z', now)).toBe('agora');
  });
});

describe('useThreatIntel', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('informa erro quando o snapshot nao existe e tenta de novo depois', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: false, status: 404 });
    vi.stubGlobal('fetch', fetchMock);
    const first = renderHook(() => useThreatIntel());
    expect(first.result.current).toEqual({ status: 'loading' });
    await waitFor(() => expect(first.result.current).toEqual({ status: 'error' }));

    const snapshot = intel({ origins: [{ ...br, attacks: 3, byCategory: { ssh: 3 } }] });
    fetchMock.mockResolvedValue({ ok: true, json: () => Promise.resolve(snapshot) });
    const second = renderHook(() => useThreatIntel());
    await waitFor(() => expect(second.result.current).toEqual({ status: 'ready', intel: snapshot }));
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock.mock.calls[0][0]).toMatch(/live\/threat-intel\.json$/);

    // Montagens seguintes reaproveitam o snapshot em cache.
    const third = renderHook(() => useThreatIntel());
    await waitFor(() => expect(third.result.current.status).toBe('ready'));
    expect(fetchMock).toHaveBeenCalledTimes(2);
    act(() => third.unmount());
  });
});
