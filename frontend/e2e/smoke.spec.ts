import { expect, test, type Page } from '@playwright/test';

const ROUTES = [
  { hash: '#/', nav: 'Início', heading: /Logs viram risco medido/ },
  { hash: '#/auditoria', nav: 'Auditoria de logs', heading: 'Relatório de auditoria' },
  { hash: '#/risco', nav: 'Risco & KRIs', heading: 'Risco medido, priorizado e acompanhado.' },
  { hash: '#/ameacas', nav: 'Ameaças ao vivo', heading: 'O que está atacando a internet agora.' },
  { hash: '#/ataque', nav: 'Anatomia do ataque', heading: 'Uma intrusão contada só pelos logs.' },
  { hash: '#/arquitetura', nav: 'Arquitetura', heading: 'Rede, módulos e fluxo de dados.' },
  { hash: '#/sobre', nav: 'Sobre', heading: 'Um projeto pensado a partir da experiência.' },
];

// Sem GPU (CI headless) o three.js pode registrar a falha ao criar o contexto WebGL;
// o site cai no fallback estatico (src/three/Scene.tsx), entao isso nao e erro do app.
const WEBGL_NOISE = /webgl|three\.webglrenderer|gpu|swiftshader|context lost/i;

function collectErrors(page: Page): string[] {
  const errors: string[] = [];
  page.on('console', (message) => {
    if (message.type() === 'error' && !WEBGL_NOISE.test(message.text())) errors.push(`${page.url()}: ${message.text()}`);
  });
  page.on('pageerror', (error) => {
    if (!WEBGL_NOISE.test(error.message)) errors.push(`${page.url()}: ${error.stack ?? error.message}`);
  });
  return errors;
}

async function expectNoHorizontalOverflow(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  expect(overflow, 'largura da pagina maior que a viewport').toBeLessThanOrEqual(0);
}

for (const route of ROUTES) {
  test(`rota ${route.hash} renderiza o titulo sem erros nem rolagem horizontal`, async ({ page }) => {
    const errors = collectErrors(page);
    await page.goto(route.hash);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(route.heading);
    await page.waitForLoadState('networkidle');
    await expectNoHorizontalOverflow(page);
    expect(errors).toEqual([]);
  });
}

test('navega por todas as paginas pelo menu principal', async ({ page, isMobile }) => {
  const errors = collectErrors(page);
  await page.goto('#/');
  const nav = page.getByRole('navigation', { name: 'Principal' });
  for (const route of [...ROUTES.slice(1), ROUTES[0]]) {
    if (isMobile) {
      await nav.getByRole('button', { name: 'Abrir menu' }).click();
    }
    await nav.getByRole('link', { name: route.nav, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`${route.hash.replace(/[/#]/g, '\\$&')}$`));
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(route.heading);
  }
  expect(errors).toEqual([]);
});

test('rota desconhecida mostra a pagina 404 com caminho de volta', async ({ page }) => {
  await page.goto('#/nao-existe');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('404');
  await page.getByRole('link', { name: 'Voltar ao início' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(ROUTES[0].heading);
});
