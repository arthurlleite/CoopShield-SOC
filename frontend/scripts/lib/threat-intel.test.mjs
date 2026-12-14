import { describe, expect, it } from 'vitest';
import { ipv4ToNumber, makePlace, parseIpCountryTable, parseIpList, radarArcs, tallyOrigins, topOrigins, topPorts } from './threat-intel.mjs';

const place = makePlace({ BR: [-14.2, -51.9, 'Brasil'], US: [39.9, -98.8, 'Estados Unidos'], DE: [51.2, 10.4, 'Alemanha'] });

describe('makePlace', () => {
  it('converte codigo ISO (qualquer caixa) em lugar com nome e coordenadas', () => {
    expect(place('br')).toEqual({ code: 'BR', name: 'Brasil', lat: -14.2, lon: -51.9 });
    expect(place('XX')).toBeNull();
    expect(place(null)).toBeNull();
    expect(place(undefined)).toBeNull();
  });
});

describe('radarArcs', () => {
  it('monta os pares origem -> destino e descarta pais desconhecido e ataque domestico', () => {
    const body = {
      result: {
        top_0: [
          { originCountryAlpha2: 'US', targetCountryAlpha2: 'BR', value: '12.5' },
          { originCountryAlpha2: 'DE', targetCountryAlpha2: 'DE', value: '3' },
          { originCountryAlpha2: 'ZZ', targetCountryAlpha2: 'BR', value: '1' },
        ],
        meta: { dateRange: [{ startTime: '2026-12-13T00:00:00Z', endTime: '2026-12-14T00:00:00Z' }], lastUpdated: '2026-12-14T00:15:00Z' },
      },
    };
    const radar = radarArcs(body, place);
    expect(radar.arcs).toEqual([{ from: place('US'), to: place('BR'), share: 12.5 }]);
    expect(radar.window).toEqual({ startTime: '2026-12-13T00:00:00Z', endTime: '2026-12-14T00:00:00Z' });
    expect(radar.lastUpdated).toBe('2026-12-14T00:15:00Z');
  });

  it('tolera resposta sem resultado', () => {
    expect(radarArcs({}, place)).toEqual({ arcs: [], window: null, lastUpdated: null });
  });
});

describe('ipv4ToNumber', () => {
  it('converte sem estourar 32 bits', () => {
    expect(ipv4ToNumber('0.0.0.0')).toBe(0);
    expect(ipv4ToNumber('1.2.3.4')).toBe(16909060);
    expect(ipv4ToNumber('255.255.255.255')).toBe(4294967295);
  });
});

describe('parseIpCountryTable', () => {
  const csv = ['16777216,16777471,AU', '3221225984,3221226239,ZZ ', '4278190080,4294967295,US', ''].join('\n');
  const countryOf = parseIpCountryTable(csv);

  it('encontra o pais da faixa por busca binaria, inclusive nas bordas', () => {
    expect(countryOf('1.0.0.0')).toBe('AU');
    expect(countryOf('1.0.0.255')).toBe('AU');
    expect(countryOf('192.0.2.10')).toBe('ZZ');
    expect(countryOf('255.255.255.255')).toBe('US');
  });

  it('devolve null fora de qualquer faixa', () => {
    expect(countryOf('0.255.255.255')).toBeNull();
    expect(countryOf('1.0.1.0')).toBeNull();
    expect(countryOf('200.0.0.1')).toBeNull();
  });
});

describe('parseIpList', () => {
  it('mantem apenas linhas que sao IPv4', () => {
    expect(parseIpList('# comentario\n198.51.100.1\r\n  203.0.113.9  \n2001:db8::1\n\nnao-e-ip\n')).toEqual(['198.51.100.1', '203.0.113.9']);
  });
});

describe('tallyOrigins / topOrigins', () => {
  const countryOf = (ip) => ({ '198.51.100.1': 'US', '198.51.100.2': 'US', '203.0.113.9': 'DE' })[ip] ?? null;

  it('soma ataques por pais e por categoria, ignorando IP sem pais', () => {
    const byCountry = new Map();
    tallyOrigins(byCountry, 'ssh', ['198.51.100.1', '203.0.113.9', '192.0.2.1'], countryOf, place);
    tallyOrigins(byCountry, 'mail', ['198.51.100.1', '198.51.100.2'], countryOf, place);
    expect(byCountry.get('US')).toMatchObject({ name: 'Estados Unidos', attacks: 3, byCategory: { ssh: 1, mail: 2 } });
    expect(byCountry.get('DE')).toMatchObject({ attacks: 1, byCategory: { ssh: 1 } });
    expect(topOrigins(byCountry).map((o) => o.code)).toEqual(['US', 'DE']);
    expect(topOrigins(byCountry, 1)).toHaveLength(1);
  });
});

describe('topPorts', () => {
  it('extrai as portas da resposta do DShield e ignora os metadados', () => {
    const json = { limit: 10, date: '2026-12-13', 0: { rank: 1, targetport: 23, records: 900, targets: 10, sources: 300 }, 1: { rank: 2, targetport: 22, records: 800, sources: 250 }, 2: null };
    expect(topPorts(json)).toEqual([
      { port: 23, records: 900, sources: 300 },
      { port: 22, records: 800, sources: 250 },
    ]);
  });
});
