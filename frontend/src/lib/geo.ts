import type { GlobeData } from './globe';
import type { LogAuditReport } from './report';

export const HQ = { city: 'Curitiba (sede)', lat: -25.4284, lon: -49.2733 };

export interface GeoOrigin {
  key: string;
  city: string;
  country: string;
  lat: number;
  lon: number;
  events: number;
  hostile: boolean;
  ips: string[];
}

const isPrivate = (ip: string) => /^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(ip);

/**
 * Agrega as localizacoes externas presentes nos eventos do relatorio. Uma origem e
 * "hostil" quando algum IP dela aparece em achados da auditoria.
 */
export function externalOrigins(report: LogAuditReport): GeoOrigin[] {
  const flagged = new Set(report.findings.flatMap((f) => f.affectedIps));
  const byCity = new Map<string, GeoOrigin>();
  for (const r of report.records) {
    const geo = r.geo;
    if (!geo || geo.latitude == null || geo.longitude == null) continue;
    const ip = [r.sourceIp, r.destinationIp].find((candidate) => candidate && !isPrivate(candidate));
    if (!ip) continue;
    // Mesma cidade da sede = acesso remoto legitimo de dentro do pais; ainda assim conta.
    const key = `${geo.city}|${geo.countryIso}`;
    const current =
      byCity.get(key) ??
      ({ key, city: geo.city, country: geo.countryIso, lat: geo.latitude, lon: geo.longitude, events: 0, hostile: false, ips: [] } satisfies GeoOrigin);
    current.events++;
    if (!current.ips.includes(ip)) current.ips.push(ip);
    if (flagged.has(ip)) current.hostile = true;
    byCity.set(key, current);
  }
  return [...byCity.values()]
    .filter((o) => Math.hypot(o.lat - HQ.lat, o.lon - HQ.lon) > 0.5)
    .sort((a, b) => Number(b.hostile) - Number(a.hostile) || b.events - a.events);
}

/** Cenario da auditoria: arcos das origens externas ate a sede. */
export function scenarioToGlobe(origins: GeoOrigin[]): GlobeData {
  return {
    arcs: origins.map((o) => ({
      id: o.key,
      from: { lat: o.lat, lon: o.lon },
      to: { lat: HQ.lat, lon: HQ.lon },
      tone: o.hostile ? 'hostile' : 'legit',
      weight: o.hostile ? 1 : 0.5,
    })),
    hotspots: [],
    showHq: true,
    spin: false,
  };
}
