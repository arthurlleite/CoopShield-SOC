// Funcoes puras usadas por scripts/fetch-threat-intel.mjs. Ficam separadas do script
// (que faz rede e grava arquivo) para poderem ser testadas sem acesso externo.

/** Cria a funcao que converte um codigo ISO-3166 alfa-2 em lugar plotavel no globo. */
export function makePlace(centroids) {
  return (code) => {
    const c = centroids[code?.toUpperCase?.()];
    return c ? { code: code.toUpperCase(), name: c[2], lat: c[0], lon: c[1] } : null;
  };
}

/** Pares origem -> destino da resposta do Cloudflare Radar (layer7/top/attacks). */
export function radarArcs(body, place) {
  const rows = body?.result?.top_0 ?? [];
  const meta = body?.result?.meta ?? {};
  const arcs = [];
  for (const row of rows) {
    const from = place(row.originCountryAlpha2);
    const to = place(row.targetCountryAlpha2);
    if (!from || !to || from.code === to.code) continue;
    arcs.push({ from, to, share: Number(row.value) });
  }
  return {
    arcs,
    window: meta.dateRange?.[0] ?? null,
    lastUpdated: meta.lastUpdated ?? null,
  };
}

/** "1.2.3.4" -> 16909060 (inteiro sem sinal; Number para nao estourar 32 bits). */
export const ipv4ToNumber = (ip) => ip.split('.').reduce((acc, octet) => acc * 256 + Number(octet), 0);

/**
 * Le a base CSV "inicio,fim,pais" (ip-location-db, faixas ordenadas e numericas) e
 * devolve a consulta IP -> pais por busca binaria.
 */
export function parseIpCountryTable(csv) {
  const rows = csv.trim().split('\n');
  const starts = new Float64Array(rows.length);
  const ends = new Float64Array(rows.length);
  const codes = new Array(rows.length);
  rows.forEach((line, i) => {
    const [start, end, cc] = line.split(',');
    starts[i] = Number(start);
    ends[i] = Number(end);
    codes[i] = cc?.trim();
  });
  return (ip) => {
    const n = ipv4ToNumber(ip);
    let lo = 0;
    let hi = starts.length - 1;
    while (lo <= hi) {
      const mid = (lo + hi) >> 1;
      if (n < starts[mid]) hi = mid - 1;
      else if (n > ends[mid]) lo = mid + 1;
      else return codes[mid];
    }
    return null;
  };
}

/** Lista texto do blocklist.de: um IPv4 por linha; o resto e descartado. */
export const parseIpList = (text) =>
  text
    .split('\n')
    .map((l) => l.trim())
    .filter((l) => /^\d+\.\d+\.\d+\.\d+$/.test(l));

/** Soma os IPs de uma categoria ao mapa pais -> origem (ataques totais e por categoria). */
export function tallyOrigins(byCountry, categoryId, ips, countryOf, place) {
  for (const ip of ips) {
    const where = place(countryOf(ip));
    if (!where) continue;
    const current = byCountry.get(where.code) ?? { ...where, attacks: 0, byCategory: {} };
    current.attacks++;
    current.byCategory[categoryId] = (current.byCategory[categoryId] ?? 0) + 1;
    byCountry.set(where.code, current);
  }
  return byCountry;
}

/** Paises com mais ataques primeiro, limitado a `limit`. */
export const topOrigins = (byCountry, limit = 60) => [...byCountry.values()].sort((x, y) => y.attacks - x.attacks).slice(0, limit);

/** Portas mais visadas da resposta do DShield (objeto indexado + metadados). */
export const topPorts = (json) =>
  Object.values(json)
    .filter((p) => p && typeof p === 'object' && 'targetport' in p)
    .map((p) => ({ port: p.targetport, records: p.records, sources: p.sources }));
