import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

// Testes unitarios e de componente (jsdom). As cenas WebGL (src/three) nao sao
// importadas pelos testes; o comportamento no navegador real fica com o Playwright
// (e2e/). A cobertura mede a logica pura: src/lib e os helpers dos scripts.
export default defineConfig({
  plugins: [react()],
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{ts,tsx}', 'scripts/**/*.test.mjs'],
    setupFiles: ['./src/test/setup.ts'],
    restoreMocks: true,
    coverage: {
      provider: 'v8',
      include: ['src/lib/**/*.ts', 'scripts/lib/**/*.mjs'],
      // globe.ts so declara tipos (nada executavel para medir); testes nao contam.
      exclude: ['src/lib/globe.ts', '**/*.test.*'],
      reporter: ['text', 'html', 'lcov', 'json-summary'],
      reportsDirectory: './coverage',
      thresholds: {
        lines: 95,
        statements: 95,
        functions: 95,
        branches: 90,
      },
    },
  },
});
