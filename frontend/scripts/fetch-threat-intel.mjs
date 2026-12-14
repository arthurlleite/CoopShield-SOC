// Coleta inteligencia de ameacas REAL e publica um snapshot estatico para o globo.
//
//   - Cloudflare Radar (camada 7): pares pais de origem -> pais de destino dos ataques
//     mitigados nas ultimas 24 h. Requer CLOUDFLARE_API_TOKEN (gratuito).
//   - blocklist.de: IPs reportados nas ultimas 48 h por atacar servidores, por servico,
//     geolocalizados por pais com a base publica ip-location-db (CC0). Sem chave.
//   - SANS Internet Storm Center / DShield: portas mais visadas. Sem chave.
//
// Roda no GitHub Actions (de hora em hora) antes do build do site. Nenhum segredo vai
// para o navegador: o site so le o JSON gerado. Se uma fonte falhar, as demais seguem;
// se todas falharem, o snapshot anterior e mantido.
//
// Uso: CLOUDFLARE_API_TOKEN=... node scripts/fetch-threat-intel.mjs
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const OUT = resolve(here, '../public/live/threat-intel.json');
const CENTROIDS = JSON.parse(readFileSync(resolve(here, '../src/data/country-centroids.json'), 'utf8'));
const USER_AGENT = 'coopshield-soc-threatmap/1.0 (+https://github.com/arthurlleite/CoopShield-SOC)';
const GEO_DB_URL = 'https://cdn.jsdelivr.net/npm/@ip-location-db/geo-whois-asn-country/geo-whois-asn-country-ipv4-num.csv';

async function getJson(url, headers = {}) {
  const response = await fetch(url, { headers: { 'User-Agent': USER_AGENT, Accept: 'application/json', ...headers }, signal: AbortSignal.timeout(20000) });
  if (!response.ok) throw new Error(`${response.status} ${response.statusText} em ${new URL(url).host}`);
  return response.json();
}

const place = (code) => {
  const c = CENTROIDS[code?.toUpperCase?.()];
  return c ? { code: code.toUpperCase(), name: c[2], lat: c[0], lon: c[1] } : null;
};

async function cloudflareRadar(token) {
  const url = 'https://api.cloudflare.com/client/v4/radar/attacks/layer7/top/attacks?limit=40&dateRange=1d&limitDirection=ORIGIN&limitPerLocation=4&format=json';
  const body = await getJson(url, { Authorization: `Bearer ${token}` });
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

/** Base publica IP->pais (CC0, ip-location-db / geo-whois-asn-country), consultada localmente. */
async function loadIpCountryTable() {
  const response = await fetch(GEO_DB_URL, { headers: { 'User-Agent': USER_AGENT }, signal: AbortSignal.timeout(60000) });
  if (!response.ok) throw new Error(`${response.status} ao baixar a base IP->pais`);
  const rows = (await response.text()).trim().split('\n');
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
    const n = ip.split('.').reduce((acc, octet) => acc * 256 + Number(octet), 0);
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

/** blocklist.de: IPs reportados nas ultimas 48 h por atacar servidores, por tipo de servico. */
const BLOCKLIST_CATEGORIES = [
  ['ssh', 'SSH (força bruta)'],
  ['mail', 'E-mail (SMTP/IMAP/POP3)'],
  ['apache', 'Web (Apache/HTTP)'],
  ['bruteforcelogin', 'Login web (força bruta)'],
  ['ftp', 'FTP'],
  ['sip', 'VoIP (SIP)'],
  ['bots', 'Bots e spam em formulários'],
];

async function blocklistDe(countryOf) {
  const byCountry = new Map();
  const categories = [];
  for (const [id, label] of BLOCKLIST_CATEGORIES) {
    const response = await fetch(`https://lists.blocklist.de/lists/${id}.txt`, { headers: { 'User-Agent': USER_AGENT }, signal: AbortSignal.timeout(60000) });
    if (!response.ok) continue;
    const ips = (await response.text()).split('\n').map((l) => l.trim()).filter((l) => /^\d+\.\d+\.\d+\.\d+$/.test(l));
    categories.push({ id, label, ips: ips.length });
    for (const ip of ips) {
      const where = place(countryOf(ip));
      if (!where) continue;
      const current = byCountry.get(where.code) ?? { ...where, attacks: 0, byCategory: {} };
      current.attacks++;
      current.byCategory[id] = (current.byCategory[id] ?? 0) + 1;
      byCountry.set(where.code, current);
    }
  }
  if (categories.length === 0) throw new Error('nenhuma lista do blocklist.de respondeu');
  return { origins: [...byCountry.values()].sort((x, y) => y.attacks - x.attacks).slice(0, 60), categories };
}

async function dshieldPorts() {
  const top = await getJson('https://isc.sans.edu/api/topports/records/10?json');
  return Object.values(top)
    .filter((p) => p && typeof p === 'object' && 'targetport' in p)
    .map((p) => ({ port: p.targetport, records: p.records, sources: p.sources }));
}

const snapshot = { generatedAt: new Date().toISOString(), sources: [], arcs: [], origins: [], categories: [], ports: [], window: null };

const token = process.env.CLOUDFLARE_API_TOKEN;
if (token) {
  try {
    const radar = await cloudflareRadar(token);
    snapshot.arcs = radar.arcs;
    snapshot.window = radar.window;
    snapshot.sources.push({
      id: 'cloudflare-radar',
      name: 'Cloudflare Radar',
      description: 'Ataques de camada 7 (HTTP) mitigados: país de origem → país do alvo, últimas 24 h',
      url: 'https://radar.cloudflare.com/security',
      license: 'CC BY-NC 4.0',
      updatedAt: radar.lastUpdated,
    });
    console.log(`Cloudflare Radar: ${radar.arcs.length} pares origem -> destino`);
  } catch (error) {
    console.warn(`Cloudflare Radar indisponivel: ${error.message}`);
  }
} else {
  console.log('CLOUDFLARE_API_TOKEN ausente: pares origem -> destino nao serao coletados.');
}

try {
  const countryOf = await loadIpCountryTable();
  const bl = await blocklistDe(countryOf);
  snapshot.origins = bl.origins;
  snapshot.categories = bl.categories;
  const total = bl.categories.reduce((sum, c) => sum + c.ips, 0);
  snapshot.sources.push({
    id: 'blocklist-de',
    name: 'blocklist.de',
    description: `${total.toLocaleString('pt-BR')} IPs reportados nas últimas 48 h por atacar servidores (SSH, e-mail, web, FTP, VoIP), geolocalizados por país (ip-location-db, CC0)`,
    url: 'https://www.blocklist.de',
    license: 'Uso livre, com atribuição',
    updatedAt: snapshot.generatedAt,
  });
  console.log(`blocklist.de: ${total} IPs em ${bl.origins.length} paises`);
} catch (error) {
  console.warn(`blocklist.de indisponivel: ${error.message}`);
}

try {
  snapshot.ports = await dshieldPorts();
  snapshot.sources.push({
    id: 'sans-isc-dshield',
    name: 'SANS Internet Storm Center (DShield)',
    description: 'Portas mais visadas na rede mundial de sensores, últimas 24 h',
    url: 'https://isc.sans.edu',
    license: 'Atribuição: SANS Technology Institute, Internet Storm Center',
    updatedAt: snapshot.generatedAt,
  });
} catch (error) {
  console.warn(`DShield indisponivel: ${error.message}`);
}

if (snapshot.sources.length === 0) {
  console.warn(existsSync(OUT) ? 'Nenhuma fonte respondeu: mantendo o snapshot anterior.' : 'Nenhuma fonte respondeu e nao ha snapshot anterior.');
  process.exit(0);
}
mkdirSync(dirname(OUT), { recursive: true });
writeFileSync(OUT, JSON.stringify(snapshot));
console.log(`Snapshot -> ${OUT}`);
