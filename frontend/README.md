# CoopShield SOC — Frontend

> Projeto independente, educacional e de portfólio. Todos os dados, usuários, eventos,
> transações e incidentes apresentados são sintéticos.

Site do CoopShield SOC, publicado em **https://arthurlleite.github.io/CoopShield-SOC/**.
O mesmo build roda de dois jeitos ([ADR-007](../docs/adr/ADR-007-demo-live-mode.md)):

- **Demonstração (padrão):** 100% estático, sem backend nem segredos
  ([ADR-005](../docs/adr/ADR-005-github-pages-demo.md)). A auditoria de logs lê o relatório
  real gerado por `backend/logaudit`; as páginas do SOC usam um motor local que reproduz o
  backend (simulador, 15 regras de detecção, motor de risco, máquinas de estado de alertas e
  incidentes, playbooks simulados, classificação e destokenização) sobre dados sintéticos.
- **Ao vivo:** depois de entrar em `#/entrar`, as mesmas telas consomem a API REST real, com
  JWT, Kafka e MongoDB.

## Stack

React 19 · TypeScript 6 · Vite 8 · React Router 7 (HashRouter) · Three.js r187 ·
React Three Fiber 9 · drei · postprocessing (bloom) · oxlint.

## Executar

Pré-requisito: Node.js 22+.

```bash
cd frontend
npm install
npm run dev          # http://localhost:5173
npm run build        # tsc -b + vite build -> dist/
npm run lint         # oxlint
npm test             # Vitest (unitários e componentes)
npm run test:coverage  # com metas de cobertura de src/lib e scripts/lib
npm run test:e2e     # smoke E2E com Playwright sobre o build (rode npm run build antes)
npm run sbom         # SBOM CycloneDX das dependências de produção -> sbom/
npm run sync:data    # copia o relatório de samples/log-audit/report para public/
npm run gen:globe    # regenera os pontos dos continentes (Natural Earth 1:110m)
```

## Páginas

| Rota | Conteúdo |
|------|----------|
| `#/` | Hero com globo 3D (conexões externas reais do cenário), motivação, pipeline, campos auditados, detectores, frameworks e stack |
| `#/auditoria` | Relatório interativo em abas: visão geral, achados com evidências, KRIs, linha do tempo, plano 5W2H, pessoas, rede e explorador de eventos (data, hora, pessoa, ID, IP:porta, MAC, protocolo, VLAN, local) |
| `#/risco` | Régua de risco, matriz 5×5, registro de riscos, 10 KRIs e mapeamento de normas |
| `#/ataque` | Anatomia do ataque pela Cyber Kill Chain × MITRE ATT&CK e linha do tempo de 24 h |
| `#/arquitetura` | Topologia de rede 3D interativa (VLANs, DMZ, VPN, caminho do ataque), segmentação e módulos |
| `#/sobre` | Motivação, princípios e roadmap |
| `#/entrar` | Escolha do modo: login na API (URL configurável, atalhos para os usuários sintéticos locais) ou perfil simulado da demonstração |
| `#/soc` | Painel do SOC (RF-16): alertas ativos, incidentes abertos e críticos, MTTD/MTTA/MTTR, alertas por severidade e status, regras e táticas MITRE mais acionadas, distribuição do risco. Atualiza sozinho (15 s ao vivo) |
| `#/soc/alertas` | Centro de alertas: filtros por status e severidade, detalhe com fatores de risco, evidências e histórico, transições permitidas pela máquina de estados (com justificativa quando exigida) e promoção a incidente |
| `#/soc/incidentes` e `#/soc/incidentes/:id` | Investigação (RF-13): ciclo de vida NIST SP 800-61, linha do tempo com notas, alertas vinculados, evidências e playbook recomendado com passos por fase e execução simulada; encerramento com classificação e resumo (crítico exige Gerente de SOC) |
| `#/laboratorio` | Laboratório (RF-17): cenário + personagem + quantidade de eventos, e o pipeline acompanhado ao vivo pelo `correlationId`: eventos → detecções → risco → alertas |
| `#/protecao-de-dados` | Pré-visualização da classificação de campos, destokenização com justificativa e trilha de auditoria (Auditora e Gerente de SOC) |

Uma página que exige um perfil que o usuário não tem mostra "sem permissão para este perfil",
com a matriz de perfis, em vez de um erro técnico.

## Modos e conexão com o backend

**Demonstração.** É o modo padrão (inclusive no GitHub Pages). O indicador "Demo · perfil" na
navegação leva a `#/entrar`, onde dá para trocar o perfil simulado (Analista, Gerente, Auditora,
Atendente, Gerente de unidade, Administradora de TI) e ver as permissões de cada um. O estado da
demonstração fica no `sessionStorage` da aba; "Restaurar dados da demonstração" volta ao
histórico inicial, que é gerado pelo próprio motor nas últimas ~60 horas. Os valores sensíveis
são sintéticos e impossíveis de pertencer a alguém: e-mails em `example.com`, o cartão de teste
`4111 1111 1111 1111` e telefones `5555`. Nenhum CPF é gerado.

**Ao vivo.** Suba a stack (`cd infrastructure && docker compose up --build`) e entre em `#/entrar`:

| Onde o site está | URL da API a usar |
|------------------|-------------------|
| nginx do compose (`http://localhost:8081`) | vazio (mesma origem: o nginx faz proxy de `/api/`) |
| `npm run dev` / `npm run preview` | `http://localhost:8080` |
| GitHub Pages | `http://localhost:8080` (sugerido automaticamente) |

O site público (HTTPS) consegue chamar `http://localhost` no Chrome e no Edge, porque
`localhost` é tratado como origem confiável; o backend já libera
`https://arthurlleite.github.io` no CORS e responde ao preflight de Private Network Access.
Outros navegadores podem bloquear essa chamada; nesse caso, use o site servido pelo compose.

Os atalhos da tela de login preenchem os usuários `synthetic-<perfil>-01` com a senha
sintética documentada em [`backend/README.md`](../backend/README.md), válidos apenas no perfil
local do backend.

A URL da API segue esta precedência: valor salvo na tela de login (`localStorage`) →
`VITE_API_URL` no build → sugestão pela origem da página. Para gerar um build já apontado para
outra API:

```bash
VITE_API_URL=https://soc.exemplo.local npm run build
```

A origem de `VITE_API_URL` também entra no `connect-src` da CSP.

**Tokens.** O access token fica só em memória (some ao recarregar e não é legível por outras
abas). O refresh token fica no `sessionStorage`, restrito à aba e apagado ao fechá-la, para a
sessão sobreviver a um recarregamento: ao abrir a página, o site troca esse refresh token por
um novo par e confirma a identidade em `/api/v1/me`. A troca é um compromisso consciente: um
XSS conseguiria ler o refresh token (cookies `HttpOnly` evitariam isso, mas exigiriam CSRF e
mesma origem, o que o site público não tem). A mitigação é a CSP estrita (`script-src 'self'`,
sem scripts de terceiros), a vida curta dos tokens e a revogação no logout
(`POST /api/v1/auth/logout`). Em 401, o cliente renova uma única vez e repete a chamada; se a
renovação falhar, a sessão termina e o site volta ao modo demonstração com um aviso.

**Rastreabilidade.** Toda requisição leva um `X-Correlation-Id` novo; erros mostram esse id
(e o `requestId` da destokenização, quando houver) para encontrar a chamada nos logs do
backend. Timeouts de 15 s e erros tipados (400, 401, 403, 404, 409, 429, 5xx, rede).

## Estrutura

```
src/
├── components/   Layout, NavMenu (grupos e indicador de modo), soc (estados de carga,
│                 erro, permissão, painel lateral), gráficos, explorador de eventos, ui
├── three/        GlobeScene (pontos + shaders + arcos animados), NetworkScene, Scene (lazy + fallback)
├── pages/        uma página por rota (as do SOC carregadas sob demanda)
├── lib/
│   ├── api/      tipos que espelham os DTOs do backend e o cliente HTTP
│   ├── demo/     catálogos (regras e playbooks convertidos dos YAML), motor, histórico e estado
│   ├── gateway.ts      DataGateway: mesma interface para LIVE (API) e DEMO (motor local)
│   ├── session.ts      modo, login, tokens e restauração da sessão
│   ├── socModel.ts     máquinas de estado e matriz de perfis espelhadas do backend
│   ├── dataProtection.ts  classificador, mascaramento e formato de token
│   └── …         relatório, formatação, geo, ameaças
├── data/         conteúdo estático e land-points.json (gerado)
└── styles/       global.css (tema escuro, tokens) e soc.css (páginas do SOC)
```

A lógica fica em funções puras em `src/lib` (cobertas pelo Vitest); as páginas só renderizam.
As regras e os playbooks da demonstração são cópias em JSON dos YAML de `backend/detection` e
`backend/playbook` (`src/lib/demo/fixtures`); um teste garante que toda regra aponta para um
playbook que a cobre.
```

## Decisões de design

- **3D sob demanda:** as cenas Three.js ficam num chunk separado carregado com
  `React.lazy`. Sem WebGL, o site exibe um fallback e continua funcional.
- **Movimento com propósito:** o globo e o texto do hero respondem à rolagem e ao mouse, os
  cartões inclinam em 3D com spotlight sob o cursor (só em ponteiros finos) e as páginas
  trocam com transição. Tudo é desligado com `prefers-reduced-motion`.
- **Gráficos acessíveis:** nível de risco sempre com **ícone + rótulo + cor**, nunca só cor.
  As cores de série foram validadas contra a superfície escura (contraste e daltonismo),
  com tooltip em todo gráfico e tabela equivalente para os dados.
- **Responsivo:** testado de 390 px a 1440 px sem rolagem horizontal; tabelas largas rolam
  dentro do próprio contêiner.

## Segurança

- **Content-Security-Policy** injetada no build (`script-src 'self'`, `object-src 'none'`,
  `form-action 'none'`), sem scripts nem fontes de terceiros.
- `npm audit --omit=dev` roda no CI; dependências atualizadas sem vulnerabilidades
  conhecidas no momento do build.
- `connect-src` libera apenas a própria origem, `http://localhost:*`, `http://127.0.0.1:*`
  e a origem de `VITE_API_URL` (quando definida no build).
- Nenhum segredo nem chamada a backend no modo demonstração.

## Publicação

O workflow [`.github/workflows/pages.yml`](../.github/workflows/pages.yml) sincroniza o
relatório de exemplo, roda lint e build e publica `dist/` no GitHub Pages a cada push na
`main` que altere o frontend ou a amostra. O `base: './'` do Vite e o `HashRouter` permitem
que o mesmo build sirva na raiz (Nginx/Docker) e em subcaminho (Pages).

## Imagem Docker

```bash
docker build -t coopshield-soc-frontend -f frontend/Dockerfile frontend
docker run -p 8081:8080 coopshield-soc-frontend
```

## Limitações

- A auditoria de logs (`#/auditoria`) continua lendo o relatório de exemplo versionado, mesmo
  no modo ao vivo.
- A API não expõe os eventos de uma execução do laboratório; no modo ao vivo a etapa de
  eventos mostra a contagem publicada, e as demais etapas vêm da API pelo `correlationId`.
- Os tokens da demonstração usam um hash não criptográfico (não há segredo no navegador); no
  backend são HMAC-SHA256 com chave secreta.
