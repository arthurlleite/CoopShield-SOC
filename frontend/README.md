# CoopShield SOC — Frontend

> Projeto independente, educacional e de portfólio. Todos os dados, usuários, eventos,
> transações e incidentes apresentados são sintéticos.

Site do CoopShield SOC, publicado em **https://arthurlleite.github.io/CoopShield-SOC/**.
Roda em **modo demonstração**: é 100% estático e lê o relatório real gerado pelo módulo
`backend/logaudit` (`samples/log-audit/report/report.json`), sem backend nem segredos
embarcados ([ADR-005](../docs/adr/ADR-005-github-pages-demo.md)).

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

## Estrutura

```
src/
├── components/   Layout, gráficos (matriz, bullet de KRI, barras, linha do tempo),
│                 explorador de eventos, Motion (progresso de rolagem), useCardTilt, ui
├── three/        GlobeScene (pontos + shaders + arcos animados), NetworkScene, Scene (lazy + fallback)
├── pages/        uma página por rota
├── lib/          tipos do relatório (espelham o JSON do backend), formatação, geo
├── data/         conteúdo estático e land-points.json (gerado)
└── styles/       global.css (tema escuro, tokens de cor validados)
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

- Modo *live* (conectado à API) ainda não implementado nas páginas; o site usa o relatório
  de exemplo versionado.
- Testes automatizados de frontend (Vitest/Playwright) ficam para a Fase 12.
