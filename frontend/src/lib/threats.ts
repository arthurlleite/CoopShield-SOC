import { useEffect, useState } from 'react';
import type { GlobeData } from './globe';

/** Snapshot gerado por scripts/fetch-threat-intel.mjs (GitHub Actions, de hora em hora). */
export interface ThreatPlace {
  code: string;
  name: string;
  lat: number;
  lon: number;
}

export interface ThreatArc {
  from: ThreatPlace;
  to: ThreatPlace;
  /** Percentual do total de ataques de camada 7 no periodo. */
  share: number;
}

export interface ThreatOrigin extends ThreatPlace {
  attacks: number;
  byCategory: Record<string, number>;
}

export interface ThreatSource {
  id: string;
  name: string;
  description: string;
  url: string;
  license: string;
  updatedAt: string | null;
}

export interface ThreatIntel {
  generatedAt: string;
  sources: ThreatSource[];
  arcs: ThreatArc[];
  origins: ThreatOrigin[];
  categories: { id: string; label: string; ips: number }[];
  ports: { port: number; records: number; sources: number }[];
  window: { startTime: string; endTime: string } | null;
}

export const THREATS_URL = `${import.meta.env.BASE_URL}live/threat-intel.json`;

type State = { status: 'loading' } | { status: 'error' } | { status: 'ready'; intel: ThreatIntel };

let cache: Promise<ThreatIntel> | null = null;

export function useThreatIntel(): State {
  const [state, setState] = useState<State>({ status: 'loading' });
  useEffect(() => {
    let alive = true;
    cache ??= fetch(THREATS_URL, { cache: 'no-cache' }).then((r) => {
      if (!r.ok) throw new Error(String(r.status));
      return r.json() as Promise<ThreatIntel>;
    });
    cache
      .then((intel) => alive && setState({ status: 'ready', intel }))
      .catch(() => {
        cache = null;
        if (alive) setState({ status: 'error' });
      });
    return () => {
      alive = false;
    };
  }, []);
  return state;
}

/** Converte o snapshot em arcos e colunas para o globo. */
export function threatsToGlobe(intel: ThreatIntel): GlobeData {
  const maxShare = Math.max(...intel.arcs.map((a) => a.share), 1);
  const maxAttacks = Math.max(...intel.origins.map((o) => o.attacks), 1);
  return {
    arcs: intel.arcs.slice(0, 40).map((a, i) => ({
      id: `${a.from.code}-${a.to.code}-${i}`,
      from: a.from,
      to: a.to,
      tone: 'live',
      weight: Math.max(0.15, a.share / maxShare),
    })),
    hotspots: intel.origins.slice(0, 40).map((o) => ({
      id: o.code,
      lat: o.lat,
      lon: o.lon,
      // Escala logaritmica: os EUA nao achatam o resto do mundo.
      intensity: Math.max(0.08, Math.log10(o.attacks + 1) / Math.log10(maxAttacks + 1)),
    })),
    showHq: false,
    spin: true,
  };
}

/** "ha 12 min", "ha 3 h" */
export function timeAgo(iso: string, now = Date.now()): string {
  const minutes = Math.max(0, Math.round((now - new Date(iso).getTime()) / 60000));
  if (minutes < 1) return 'agora';
  if (minutes < 60) return `há ${minutes} min`;
  const hours = Math.round(minutes / 60);
  if (hours < 48) return `há ${hours} h`;
  return `há ${Math.round(hours / 24)} dias`;
}
