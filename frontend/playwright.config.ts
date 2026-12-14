import { defineConfig, devices } from '@playwright/test';

// Smoke E2E do site estatico (o mesmo build publicado no GitHub Pages), servido pelo
// `vite preview`. Rode `npm run build` antes. So Chromium: e o navegador instalado no CI.
// Porta propria (nao a 4173 padrao do `vite preview`) para nao reaproveitar por engano
// outro preview aberto na maquina. Sobrescreva com E2E_PORT.
const PORT = Number(process.env.E2E_PORT ?? 4179);
const isCI = Boolean(process.env.CI);

export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: isCI,
  retries: isCI ? 1 : 0,
  reporter: isCI ? [['list'], ['html', { open: 'never' }], ['github']] : [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: `http://localhost:${PORT}/`,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'desktop',
      use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } },
    },
    {
      name: 'mobile',
      use: { ...devices['Desktop Chrome'], viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true },
    },
  ],
  webServer: {
    command: `npm run preview -- --port ${PORT} --strictPort`,
    url: `http://localhost:${PORT}/`,
    reuseExistingServer: !isCI,
    timeout: 60_000,
  },
});
