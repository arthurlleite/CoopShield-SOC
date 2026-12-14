// Gera src/data/country-centroids.json: { "BR": [lat, lon, "Brasil"], ... }
// Fonte: Natural Earth 1:50m (world-atlas, dominio publico) + nomes ISO em portugues.
// Uso: npm run gen:countries
import { readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { geoArea, geoCentroid } from 'd3-geo';
import countries from 'i18n-iso-countries';
import { feature } from 'topojson-client';

const require = createRequire(import.meta.url);
countries.registerLocale(require('i18n-iso-countries/langs/pt.json'));
const here = dirname(fileURLToPath(import.meta.url));
const topology = JSON.parse(readFileSync(require.resolve('world-atlas/countries-50m.json'), 'utf8'));
const collection = feature(topology, topology.objects.countries);

const out = {};
for (const f of collection.features) {
  const alpha2 = f.id ? countries.numericToAlpha2(String(f.id).padStart(3, '0')) : undefined;
  if (!alpha2) continue;
  // Para paises com territorios distantes (ex.: FR, US), usa o maior poligono.
  let geometry = f;
  if (f.geometry.type === 'MultiPolygon') {
    const largest = f.geometry.coordinates
      .map((coords) => ({ type: 'Feature', geometry: { type: 'Polygon', coordinates: coords } }))
      .sort((a, b) => geoArea(b) - geoArea(a))[0];
    geometry = largest;
  }
  const [lon, lat] = geoCentroid(geometry);
  out[alpha2] = [Math.round(lat * 100) / 100, Math.round(lon * 100) / 100, countries.getName(alpha2, 'pt') ?? alpha2];
}

// Territorios pequenos ausentes na escala 1:50m.
const extras = {
  SG: [1.35, 103.82],
  HK: [22.32, 114.17],
  MO: [22.2, 113.55],
  BH: [26.07, 50.56],
  MT: [35.94, 14.38],
  MV: [3.2, 73.22],
  MU: [-20.35, 57.55],
  SC: [-4.68, 55.49],
};
for (const [code, [lat, lon]] of Object.entries(extras)) {
  out[code] ??= [lat, lon, countries.getName(code, 'pt') ?? code];
}

const target = resolve(here, '../src/data/country-centroids.json');
writeFileSync(target, JSON.stringify(out));
console.log(`${Object.keys(out).length} paises -> ${target}`);
