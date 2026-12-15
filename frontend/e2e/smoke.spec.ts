import { expect, test, type Page } from '@playwright/test';

// group: menu suspenso da navegacao (no desktop o grupo precisa ser aberto antes do clique).
const ROUTES: { hash: string; nav: string; heading: string | RegExp; group?: 'SOC' | 'Mais' }[] = [
  { hash: '#/', nav: 'Início', heading: /Logs viram risco medido/ },
  { hash: '#/auditoria', nav: 'Auditoria de logs', heading: 'Relatório de auditoria' },
  { hash: '#/risco', nav: 'Risco & KRIs', heading: 'Risco medido, priorizado e acompanhado.' },
  { hash: '#/ameacas', nav: 'Ameaças ao vivo', heading: 'O que está atacando a internet agora.' },
  { hash: '#/soc', nav: 'Painel do SOC', heading: 'Painel do SOC', group: 'SOC' },
  { hash: '#/soc/alertas', nav: 'Alertas', heading: 'Alertas', group: 'SOC' },
  { hash: '#/soc/incidentes', nav: 'Incidentes', heading: 'Incidentes', group: 'SOC' },
  { hash: '#/laboratorio', nav: 'Laboratório', heading: 'Do cenário ao alerta, em segundos.', group: 'SOC' },
  { hash: '#/protecao-de-dados', nav: 'Proteção de dados', heading: 'Dado sensível não circula em claro.', group: 'SOC' },
  { hash: '#/ataque', nav: 'Anatomia do ataque', heading: 'Uma intrusão contada só pelos logs.', group: 'Mais' },
  { hash: '#/arquitetura', nav: 'Arquitetura', heading: 'Rede, módulos e fluxo de dados.', group: 'Mais' },
  { hash: '#/sobre', nav: 'Sobre', heading: 'Um projeto pensado a partir da experiência.', group: 'Mais' },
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

for (const route of [...ROUTES, { hash: '#/entrar', nav: '', heading: 'Demonstração ou ao vivo.' }]) {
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
    } else if (route.group) {
      await nav.getByRole('button', { name: route.group }).click();
    }
    // Links dos grupos trazem uma descricao curta depois do rotulo.
    await nav.getByRole('link', { name: new RegExp(`^${route.nav.replace(/[&]/g, '\\$&')}(\\s|$)`) }).click();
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

test('modo demonstracao de ponta a ponta: laboratorio -> alerta -> incidente -> playbook', async ({ page }) => {
  const errors = collectErrors(page);
  await page.goto('#/laboratorio');
  await page.getByRole('button', { name: /Executar cenário/ }).click();
  await page.getByRole('link', { name: /Triar no centro de alertas/ }).click({ timeout: 20_000 });
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Alertas');

  await page.getByRole('button', { name: 'Novo', exact: true }).click();
  await page.getByRole('button', { name: 'Múltiplas falhas de login seguidas de sucesso' }).first().click();
  const drawer = page.getByRole('dialog');
  await drawer.getByRole('button', { name: /Reconhecer/ }).click();
  await expect(drawer.getByText('Alerta movido para reconhecido.')).toBeVisible();
  await drawer.getByRole('button', { name: /Promover a incidente/ }).click();

  await expect(page.getByRole('heading', { level: 1 })).toHaveText(/^Incidente: Múltiplas falhas de login/);
  await page.getByRole('button', { name: /Iniciar investigação/ }).click();
  await page.getByRole('button', { name: /Executar \(simulado\)/ }).first().click();
  await expect(page.getByText(/^\[SIMULADO\]/).first()).toBeVisible();
  await expectNoHorizontalOverflow(page);
  expect(errors).toEqual([]);
});

test('perfil sem permissao ve um estado claro, nao um erro', async ({ page }) => {
  await page.goto('#/entrar');
  await page.getByRole('radio', { name: /Atendente/ }).check();
  await page.goto('#/soc/alertas');
  await expect(page.getByRole('heading', { name: 'Sem permissão para este perfil' })).toBeVisible();
  await page.goto('#/protecao-de-dados');
  await expect(page.getByRole('heading', { name: 'Sem permissão para este perfil' })).toBeVisible();
});
