import { describe, expect, it } from 'vitest';
import sample from '../../public/data/log-audit-report.json';
import { HQ, externalOrigins, scenarioToGlobe } from './geo';
import type { LogAuditReport, LogRecord } from './report';

const report = sample as unknown as LogAuditReport;

function record(partial: Partial<LogRecord>): LogRecord {
  return {
    timestamp: '2026-12-10T03:00:00Z',
    sourceName: 'firewall.log',
    lineNumber: 1,
    sourceType: 'FIREWALL',
    observerHost: 'fw-edge-01',
    action: 'connection-denied',
    outcome: 'FAILURE',
    userName: null,
    userId: null,
    targetUserName: null,
    sessionId: null,
    sourceIp: null,
    sourcePort: null,
    sourceMac: null,
    destinationIp: null,
    destinationPort: null,
    transport: 'tcp',
    tcpFlags: null,
    vlanId: null,
    bytesOut: null,
    geo: null,
    hostName: null,
    message: null,
    ...partial,
  };
}

const lisboa = { countryIso: 'PT', city: 'Lisboa', latitude: 38.72, longitude: -9.14 };
const amsterdam = { countryIso: 'NL', city: 'Amsterdam', latitude: 52.37, longitude: 4.9 };

function minimalReport(records: LogRecord[], flaggedIps: string[] = []): LogAuditReport {
  return { ...report, records, findings: [{ ...report.findings[0], affectedIps: flaggedIps }] };
}

describe('externalOrigins', () => {
  it('agrega por cidade, conta eventos e IPs publicos distintos', () => {
    const origins = externalOrigins(
      minimalReport([
        record({ sourceIp: '198.51.100.7', destinationIp: '10.0.0.1', geo: lisboa }),
        record({ sourceIp: '198.51.100.7', destinationIp: '10.0.0.2', geo: lisboa }),
        record({ sourceIp: '10.0.0.3', destinationIp: '198.51.100.8', geo: lisboa }),
      ]),
    );
    expect(origins).toHaveLength(1);
    expect(origins[0]).toMatchObject({ key: 'Lisboa|PT', events: 3, hostile: false, ips: ['198.51.100.7', '198.51.100.8'] });
  });

  it('ignora eventos sem geolocalizacao, sem IP publico ou na propria sede', () => {
    const origins = externalOrigins(
      minimalReport([
        record({ sourceIp: '198.51.100.7', geo: null }),
        record({ sourceIp: '198.51.100.7', geo: { ...lisboa, latitude: null } }),
        record({ sourceIp: '192.168.1.10', destinationIp: '172.20.0.1', geo: lisboa }),
        record({ sourceIp: '198.51.100.9', geo: { countryIso: 'BR', city: 'Curitiba', latitude: HQ.lat, longitude: HQ.lon } }),
      ]),
    );
    expect(origins).toEqual([]);
  });

  it('marca como hostil a origem com IP citado em achado e a ordena primeiro', () => {
    const origins = externalOrigins(
      minimalReport(
        [
          record({ sourceIp: '198.51.100.1', geo: lisboa }),
          record({ sourceIp: '198.51.100.1', geo: lisboa }),
          record({ sourceIp: '203.0.113.66', geo: amsterdam }),
        ],
        ['203.0.113.66'],
      ),
    );
    expect(origins.map((o) => [o.city, o.hostile])).toEqual([
      ['Amsterdam', true],
      ['Lisboa', false],
    ]);
  });

  it('no relatorio de exemplo, encontra as origens externas e exclui a sede', () => {
    const origins = externalOrigins(report);
    expect(origins.length).toBeGreaterThan(0);
    expect(origins.some((o) => o.hostile)).toBe(true);
    for (const o of origins) expect(Math.hypot(o.lat - HQ.lat, o.lon - HQ.lon)).toBeGreaterThan(0.5);
    const firstLegit = origins.findIndex((o) => !o.hostile);
    if (firstLegit >= 0) expect(origins.slice(firstLegit).every((o) => !o.hostile)).toBe(true);
  });
});

describe('scenarioToGlobe', () => {
  it('desenha um arco de cada origem ate a sede, com peso maior para as hostis', () => {
    const data = scenarioToGlobe(externalOrigins(report));
    expect(data.showHq).toBe(true);
    expect(data.spin).toBe(false);
    expect(data.hotspots).toEqual([]);
    expect(data.arcs.length).toBeGreaterThan(0);
    for (const arc of data.arcs) {
      expect(arc.to).toEqual({ lat: HQ.lat, lon: HQ.lon });
      expect(arc.weight).toBe(arc.tone === 'hostile' ? 1 : 0.5);
    }
  });
});
