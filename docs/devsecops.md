# Testes e DevSecOps — CoopShield SOC

> Projeto independente, educacional e de portfólio. Todos os dados, usuários, eventos,
> transações e incidentes apresentados são sintéticos.

Este documento descreve o pipeline de CI do CoopShield SOC (Fase 12 do
[roadmap](roadmap.md)): o que cada workflow verifica, o que faz o build falhar, as metas de
cobertura e como rodar cada verificação na sua máquina. Ele atende ao **RNF-09** ("o
pipeline de CI deve falhar diante de build quebrado, teste obrigatório falho,
vulnerabilidade crítica ou segredo detectado") e ao **RNF-12** (testes automatizados
relevantes nas camadas de domínio, segurança, regras, risco, tokenização, autorização,
incidentes e auditoria) da [visão do produto](product/vision.md).

## Visão geral

| Workflow | Quando roda | Jobs | Bloqueia merge? |
|----------|-------------|------|:---------------:|
| [`ci.yml`](../.github/workflows/ci.yml) | push e PR na `main`, manual | `backend-build`, `frontend-build`, `frontend-e2e` | sim |
| [`security.yml`](../.github/workflows/security.yml) | push e PR na `main`, segunda-feira 06:23 UTC, manual | `secrets`, `dependency-review` (só PR), `sbom-and-vulnerabilities`, `backend-image` | sim |
| [`codeql.yml`](../.github/workflows/codeql.yml) | push e PR na `main`, segunda-feira 05:41 UTC, manual | `analyze` (Java/Kotlin, JavaScript/TypeScript, Actions) | sim, via *code scanning* |
| [`pages.yml`](../.github/workflows/pages.yml) | push na `main` (frontend/amostra), de hora em hora, manual | `build` (lint, testes, build), `deploy` | — (publica o site) |
| [`load-test.yml`](../.github/workflows/load-test.yml) | só manual | `k6` | não (informativo) |
| [`dependabot.yml`](../.github/dependabot.yml) | mensal | 1 PR agrupado por ecossistema (Maven, npm, Actions, Docker), só minor/patch | — (merge manual) |

Os jobs rodam em paralelo, o que mantém o tempo total próximo do job mais lento (o build
do backend com Testcontainers), como previsto no risco técnico R-08
([riscos técnicos](architecture/technical-risks.md)).

### O que faz o build falhar

| Condição (RNF-09) | Onde é verificada |
|-------------------|-------------------|
| Build quebrado | `backend-build` (`mvn verify`), `frontend-build` (`tsc -b && vite build`), `codeql` (compilação Java) |
| Teste obrigatório falho | `backend-build` (unitários + integração com Testcontainers), `frontend-build` (Vitest), `frontend-e2e` (Playwright) |
| Cobertura abaixo da meta | `backend-build` (JaCoCo `check`), `frontend-build` (limiares do Vitest) |
| Erro de lint | `frontend-build` (oxlint) |
| Vulnerabilidade alta ou crítica em dependência | `frontend-build` (`npm audit --omit=dev --audit-level=high`), `dependency-review` (PR, `high`), `sbom-and-vulnerabilities` (Trivy `HIGH,CRITICAL` no SBOM do backend e no lockfile do frontend) |
| Vulnerabilidade crítica na imagem do backend | `backend-image` (Trivy `CRITICAL` com correção disponível) |
| Má configuração de container | `sbom-and-vulnerabilities` (Trivy *misconfig* `HIGH,CRITICAL` nos Dockerfiles) |
| Segredo detectado | `secrets` (gitleaks) e `sbom-and-vulnerabilities` (Trivy *secret*) |
| Vulnerabilidade no código (SAST) | `codeql` (consultas `security-extended`; alertas em *Security → Code scanning*) |

Para que essas falhas impeçam o merge, a proteção da branch `main` deve exigir os checks
dos jobs acima (*Settings → Branches → Branch protection rules → Require status checks*).

## Testes

| Camada | Ferramenta | Onde | Como rodar |
|--------|-----------|------|------------|
| Domínio e casos de uso do backend | JUnit 5, AssertJ, Mockito | `backend/*/src/test` | `cd backend && mvn verify -Pno-docker` |
| Persistência, Kafka e API ponta a ponta | Testcontainers (MongoDB, Kafka), Spring Boot Test | `*IntegrationTest`, `infrastructure/mongo/Mongo*Test`, módulo `app` | `cd backend && mvn verify` (exige Docker) |
| Lógica do frontend e componentes | Vitest, Testing Library, jsdom | `frontend/src/**/*.test.ts(x)`, `frontend/scripts/lib/*.test.mjs` | `cd frontend && npm test` |
| Site publicado (smoke E2E) | Playwright (Chromium) | `frontend/e2e/` | `cd frontend && npm run build && npm run test:e2e` |
| Carga da API | k6 | `tests/load/` | ver [tests/load/README.md](../tests/load/README.md) |

O perfil Maven `no-docker` exclui os testes que sobem containers (sufixo
`IntegrationTest`, repositórios `Mongo*Test` e o módulo `app`, que sobe o contexto Spring
completo com MongoDB e Kafka). Serve para rodar o build sem Docker; o CI sempre roda tudo.

### Smoke E2E

O Playwright serve o build de produção com `vite preview` e verifica, em desktop
(1440 × 900) e em celular (390 × 844):

- cada rota (`#/`, `#/auditoria`, `#/risco`, `#/ameacas`, `#/ataque`, `#/arquitetura`,
  `#/sobre`) renderiza o seu `h1`;
- a navegação pelo menu principal percorre todas as páginas (abrindo o menu no celular);
- nenhuma página gera erro no console ou exceção não tratada;
- nenhuma página tem rolagem horizontal;
- uma rota inexistente mostra a página 404 com link de volta.

Sem GPU (como no runner do CI), o three.js pode não conseguir criar o contexto WebGL. O
site cai no *fallback* estático de `src/three/Scene.tsx`, e as mensagens de WebGL não
contam como erro. Foi este teste que expôs uma exceção real do React
(`removeChild ... not a child`) ao sair da página de arquitetura. Ela vinha da raiz React
separada do `<Html>` do drei, e os rótulos da topologia 3D passaram a ser elementos DOM
simples, posicionados a cada quadro.

## Cobertura

### Backend (JaCoCo)

O JaCoCo instrumenta os testes de todos os módulos. A meta `check` roda na fase `verify`
e falha o build. As regras são **por pacote**: cada pacote precisa atingir a meta sozinho,
e pacotes que só têm `package-info.java` (módulos ainda sem código) ficam de fora.

| Regra | Pacotes | Linhas | Branches |
|-------|---------|:------:|:--------:|
| Áreas prioritárias (RNF-12) | `domain*` e `application*` de `identity`, `accesscontrol`, `audit`, `detection`, `risk`, `logaudit`, `dataprotection`, `alert`, `incident`, `playbook`, e todo o `sharedkernel` | **≥ 80 %** | **≥ 60 %** |
| Demais módulos | `domain*` e `application*` dos outros módulos (`eventingestion`, `eventnormalization`, `simulation`, `observability`) | **≥ 50 %** | — |

As metas ficam nas propriedades `coverage.priority.line.minimum`,
`coverage.priority.branch.minimum` e `coverage.line.minimum` de
[`backend/pom.xml`](../backend/pom.xml). Elas foram escolhidas a partir do que o código
atinge só com os testes unitários (perfil `no-docker`), com folga. No CI os testes de
integração também contam, então a cobertura real é maior ou igual. Medição de dezembro de
2026 (com as Fases 8, 9 e 11 já integradas), só com testes unitários:

| Pacote prioritário com menor cobertura | Linhas | Branches |
|----------------------------------------|:------:|:--------:|
| `identity.domain` | 84,8 % | 100 % |
| `risk.domain` | 94,6 % | 68,8 % |
| `dataprotection.domain` | 95,5 % | 78,8 % |
| `incident.application` | 97,6 % | 83,3 % |
| `simulation.application` (demais módulos) | 81,2 % | 100 % |
| `eventnormalization.domain` (demais módulos) | 57,1 % | — |

Total agregado do reactor, só unitários: 76,0 % das linhas e 77,7 % dos branches. Infraestrutura
(adaptadores Mongo, Kafka e web) fica fora das metas por pacote porque é exercitada pelos
testes de integração e de ponta a ponta.

Relatórios gerados:

- por módulo: `backend/<módulo>/target/site/jacoco/index.html`;
- agregado (todos os módulos, incluindo o que os testes do `app` exercitam):
  `backend/app/target/site/jacoco-aggregate/index.html`.

No CI, o job `backend-build` publica os relatórios como artefato `backend-coverage` e
escreve a tabela de cobertura por módulo no resumo da execução.

### Frontend (Vitest + V8)

A cobertura mede a lógica pura: `src/lib/**` e os *helpers* dos scripts
(`scripts/lib/**`). Os componentes são testados, mas ficam fora da meta, e as cenas WebGL
(`src/three`) não são importadas nos testes: o comportamento delas no navegador é coberto
pelo smoke E2E.

| Métrica | Meta | Medido |
|---------|:----:|:------:|
| Linhas | ≥ 95 % | 100 % |
| Instruções | ≥ 95 % | 100 % |
| Funções | ≥ 95 % | 100 % |
| Branches | ≥ 90 % | 98,8 % |

As metas ficam em [`frontend/vitest.config.ts`](../frontend/vitest.config.ts). O job
`frontend-build` publica o relatório HTML como artefato `frontend-coverage`.

## Gates de segurança

### Análise estática (CodeQL)

`codeql.yml` analisa o backend Java (compilação manual do reactor com JDK 21), o
frontend TypeScript e os próprios workflows do GitHub Actions, com o conjunto de consultas
`security-extended`. Roda também toda semana, para aplicar consultas novas a código que
não mudou. Os alertas aparecem em *Security → Code scanning*.

### Segredos (gitleaks)

O job `secrets` usa o `gitleaks/gitleaks-action` (repositório pessoal: não precisa de
licença) com o histórico completo do Git. Em push e PR ele varre os commits novos; no
agendamento semanal e no disparo manual, o histórico inteiro. O secret scanning e o *push
protection* nativos do GitHub também estão ativos no repositório.

[`.gitleaks.toml`](../.gitleaks.toml) estende as regras padrão com duas exceções pontuais,
cada uma presa à regra, ao caminho do arquivo e ao valor exato:

1. identificadores de usuários sintéticos (`synthetic-analyst-01` e similares) em testes
   Java, que a regra `generic-api-key` confunde com chaves;
2. as duas chaves padrão do `dataprotection` em `DataProtectionProperties.java`. São
   públicas por definição (decodificam para `local-only-synthetic-...`), servem só para
   execução local com dados sintéticos e são sobrescritas por variável de ambiente em
   qualquer outro uso ([ADR-018](adr/ADR-018-protecao-de-dados-implementacao.md)).

Os logs sintéticos em `samples/` (IPs de documentação, MACs locais) não geram falso
positivo e não precisam de exceção.

### Dependências

- **`npm audit`** (`frontend-build`): falha com vulnerabilidade alta ou crítica nas
  dependências de produção.
- **Dependency review** (`dependency-review`, só em PR): falha se o PR introduz
  dependência com vulnerabilidade alta ou crítica, em qualquer ecossistema.
- **Dependabot** ([`dependabot.yml`](../.github/dependabot.yml)): mensal, um PR agrupado
  por ecossistema, só versões minor e patch, que passa pelos mesmos gates e só entra com
  merge manual. Saltos de versão maior (ex.: Spring Boot 4) são migrações planejadas, e a
  execução semanal de `security.yml` (Trivy) acusa CVEs novos entre uma rodada e outra.

### SBOM (CycloneDX)

O job `sbom-and-vulnerabilities` gera dois SBOMs CycloneDX 1.6 e os publica como artefato
`sbom` (retenção de 90 dias):

- backend: `cyclonedx-maven-plugin` agregado do reactor, só dependências de runtime
  (`backend/target/coopshield-soc-backend-bom.json` e `.xml`);
- frontend: `@cyclonedx/cyclonedx-npm`, só dependências de produção
  (`frontend/sbom/frontend-bom.json`).

### Vulnerabilidades (Trivy)

| Passo | Alvo | Severidade que falha |
|-------|------|----------------------|
| Dependências do backend | SBOM do backend (versões exatas resolvidas pelo Maven) | `HIGH`, `CRITICAL` |
| Repositório | lockfile do frontend (inclui dependências de desenvolvimento), segredos e Dockerfiles (*misconfig*) | `HIGH`, `CRITICAL` |
| Imagem do backend | imagem construída a partir de `backend/Dockerfile` (sistema e bibliotecas) | `CRITICAL` com correção disponível |

O backend é verificado pelo SBOM porque o Trivy não resolve sozinho um reactor Maven
multi-módulo (os `pom.xml` ficam fora da varredura do repositório). Na imagem, o gate é
`CRITICAL`: vulnerabilidades `HIGH` do Ubuntu da imagem base aparecem e somem conforme a
distribuição publica correções, então ficam num relatório informativo no mesmo job, sem
bloquear o merge.

Ao ligar o Trivy, ele apontou vulnerabilidades que foram corrigidas na mesma fase:

- Tomcat 10.1.55 → 10.1.63, Jackson 2.21.4 → 2.21.10, lz4-java 1.10.1 → 1.11.4 e
  snappy-java 1.1.10.5 → 1.1.10.12 (propriedades e `dependencyManagement` do
  `backend/pom.xml`, só versões de *patch*);
- container do frontend rodando como root: agora usa `nginxinc/nginx-unprivileged` na porta
  8080 (o compose publica `8081:8080`).

#### Exceções

[`.trivyignore`](../.trivyignore) lista vulnerabilidades aceitas, cada uma com
justificativa e **data de expiração**. Vencida a data, a vulnerabilidade volta a falhar o
build e a decisão precisa ser revista. Hoje há duas, ambas do Spring Framework 6.2.19, cuja
correção só existe no Spring Framework 7 (Spring Boot 4):

| CVE | Por que não é explorável aqui | Expira |
|-----|-------------------------------|--------|
| CVE-2026-47884 | SSRF/RCE via `XsltView`; o backend é uma API REST JSON, sem `XsltView` nem resolução de views | 30/06/2027 |
| CVE-2026-47890 | corrupção de stream em SSE com *view fragments*; não há SSE nem fragments | 30/06/2027 |

Toda nova exceção (no `.trivyignore` ou no `.gitleaks.toml`) precisa de justificativa no
próprio arquivo e de revisão no PR.

### Hardening dos workflows

- `permissions: contents: read` no topo de todo workflow; permissões extras só no job que
  precisa (`security-events: write` no CodeQL, `pull-requests: read` no gitleaks,
  `pages`/`id-token` no deploy).
- Actions fixadas por versão maior (`actions/checkout@v7`, `actions/setup-java@v6`,
  `actions/setup-node@v7`, `actions/upload-artifact@v7`, `github/codeql-action@v4`,
  `gitleaks/gitleaks-action@v3`, `grafana/setup-k6-action@v1`). `dependency-review-action`
  não publica tag de versão maior e fica em `v5.0.1`; o `aquasecurity/trivy-action` fica
  fixado por SHA de commit (`v0.36.0`), por ser uma action de terceiro que já teve tags
  sobrescritas num incidente de cadeia de suprimentos. O Dependabot mantém tudo atualizado.
- `concurrency` em todos os workflows: um PR novo cancela a execução anterior do mesmo PR;
  push na `main` nunca é cancelado.
- Nenhum segredo é usado pelos gates. O único segredo do repositório
  (`CLOUDFLARE_API_TOKEN`) só existe no passo de coleta de ameaças do `pages.yml`.

## Como rodar localmente

Pré-requisitos: Java 21, Maven 3.9+, Node 24 e, para os testes de integração, Docker.

```bash
# Backend: build, testes e metas de cobertura
cd backend
mvn verify                    # com Docker (tudo, como no CI)
mvn verify -Pno-docker        # sem Docker (só testes unitários)
# relatório: app/target/site/jacoco-aggregate/index.html

# Backend: SBOM
mvn cyclonedx:makeAggregateBom   # target/coopshield-soc-backend-bom.json

# Frontend
cd frontend
npm ci
npm run lint
npm test                      # Vitest
npm run test:coverage         # com metas; relatório em coverage/index.html
npm run build
npx playwright install chromium   # uma vez
npm run test:e2e              # serve dist/ na porta 4179 (E2E_PORT para mudar)
npm audit --omit=dev --audit-level=high
npm run sbom                  # sbom/frontend-bom.json

# Segredos (gitleaks instalado: https://github.com/gitleaks/gitleaks)
gitleaks git .                # histórico; usa o .gitleaks.toml da raiz
gitleaks dir .                # árvore de trabalho

# Vulnerabilidades (Trivy instalado: https://trivy.dev)
trivy sbom --severity HIGH,CRITICAL backend/target/coopshield-soc-backend-bom.json
trivy fs --scanners vuln,secret,misconfig --severity HIGH,CRITICAL \
  --skip-dirs frontend/node_modules --skip-dirs backend/target \
  --skip-files 'backend/**/pom.xml' --skip-files backend/pom.xml .

# Carga (com a stack do compose no ar)
k6 run tests/load/api-load.js
```

## Limitações conhecidas

- O CodeQL publica alertas no *code scanning*, mas só impede o merge se a proteção da
  branch exigir o check do CodeQL (configuração do repositório, fora do código).
- O teste de carga não é gate: roda sob demanda, porque a latência no runner compartilhado
  varia demais para servir de critério de merge.
- Módulos novos entram nas metas sem configuração: basta que os pacotes sigam a
  convenção `domain`/`application`. Um módulo novo das áreas prioritárias precisa ser
  incluído na primeira regra do `backend/pom.xml` para herdar a meta mais alta.
