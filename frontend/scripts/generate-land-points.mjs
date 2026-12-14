// Gera a nuvem de pontos dos continentes usada no globo 3D.
// Fonte: Natural Earth 1:110m (pacote world-atlas, dominio publico).
// Uso: node scripts/generate-land-points.mjs  -> src/data/land-points.json
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { feature } from 'topojson-client';
import { geoContains } from 'd3-geo';

const require = createRequire(import.meta.url);
const here = dirname(fileURLToPath(import.meta.url));
const topology = JSON.parse(readFileSync(require.resolve('world-atlas/land-110m.json'), 'utf8'));
const land = feature(topology, topology.objects.land);

// Esfera de Fibonacci: pontos com distribuicao quase uniforme na superficie.
const SAMPLES = 42000;
const golden = Math.PI * (3 - Math.sqrt(5));
const points = [];
for (let i = 0; i < SAMPLES; i++) {
  const y = 1 - (i / (SAMPLES - 1)) * 2;
  const theta = golden * i;
  const lat = (Math.asin(y) * 180) / Math.PI;
  let lon = ((theta * 180) / Math.PI) % 360;
  if (lon > 180) lon -= 360;
  if (lat < -60) continue; // sem Antartida: mais limpo visualmente
  if (geoContains(land, [lon, lat])) {
    points.push(Math.round(lat * 10), Math.round(lon * 10));
  }
}

const out = resolve(here, '../src/data/land-points.json');
mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, JSON.stringify(points));
console.log(`${points.length / 2} pontos -> ${out}`);
