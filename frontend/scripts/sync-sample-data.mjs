// Copia o relatorio de exemplo gerado pelo backend (samples/log-audit/report) para
// public/, de onde o site o carrega em modo demonstracao (sem backend).
// Uso: npm run sync:data
import { copyFileSync, existsSync, mkdirSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const source = resolve(here, '../../samples/log-audit/report');
const copies = [
  ['report.json', 'public/data/log-audit-report.json'],
  ['report.html', 'public/samples/log-audit-report.html'],
];

if (!existsSync(source)) {
  console.error(`Pasta de origem nao encontrada: ${source}`);
  process.exit(1);
}
for (const [from, to] of copies) {
  const target = resolve(here, '..', to);
  mkdirSync(dirname(target), { recursive: true });
  copyFileSync(resolve(source, from), target);
  console.log(`${from} -> ${to}`);
}
