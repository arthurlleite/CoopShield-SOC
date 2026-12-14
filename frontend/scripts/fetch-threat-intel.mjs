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
import { makePlace, parseIpCountryTable, parseIpList, radarArcs, tallyOrigins, topOrigins, topPorts } from './lib/threat-intel.mjs';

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

const place = makePlace(CENTROIDS);

async function cloudflareRadar(token) {
  const url = 'https://api.cloudflare.com/client/v4/radar/attacks/layer7/top/attacks?limit=40&dateRange=1d&limitDirection=ORIGIN&limitPerLocation=4&format=json';
  const body = await getJson(url, { Authorization: `Bearer ${token}` });
  return radarArcs(body, place);
}

/** Base publica IP->pais (CC0, ip-location-db / geo-whois-asn-country), consultada localmente. */
async function loadIpCountryTable() {
  const response = await fetch(GEO_DB_URL, { headers: { 'User-Agent': USER_AGENT }, signal: AbortSignal.timeout(60000) });
  if (!response.ok) throw new Error(`${response.status} ao baixar a base IP->pais`);
  return parseIpCountryTable(await response.text());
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
    const ips = parseIpList(await response.text());
    categories.push({ id, label, ips: ips.length });
    tallyOrigins(byCountry, id, ips, countryOf, place);
  }
  if (categories.length === 0) throw new Error('nenhuma lista do blocklist.de respondeu');
  return { origins: topOrigins(byCountry, 60), categories };
}

async function dshieldPorts() {
  return topPorts(await getJson('https://isc.sans.edu/api/topports/records/10?json'));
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
