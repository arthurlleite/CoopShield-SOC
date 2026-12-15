# Roadmap — CoopShield SOC

> As fases são executadas sequencialmente. Nenhuma fase é iniciada sem autorização
> explícita, e nenhuma fase é considerada concluída sem atender integralmente aos seus
> critérios de conclusão (ver seção "Definição de Fase 100% Concluída" combinada com o
> checklist específico de cada fase).

## Fases

| Fase | Nome | Escopo Principal |
|------|------|-------------------|
| 0 | Arquitetura e documentação inicial | Visão de produto, modelo de ameaça, arquitetura, catálogos iniciais, ADRs, roadmap, estrutura do repositório |
| 1 | Estrutura do back-end e front-end | Esqueleto Maven/Spring Boot modular, esqueleto React/Vite/TypeScript, Docker Compose inicial, CI mínimo de build |
| 2 | Autenticação e autorização | Módulos `identity` e `accesscontrol`: JWT, refresh token, RBAC por perfil, bloqueio temporário, auditoria de autenticação |
| 3 | MongoDB e modelos de domínio | Coleções, índices, TTL, modelos de domínio das entidades principais |
| 4 | Kafka e ingestão de eventos | Tópicos, produtores/consumidores, idempotência, dead-letter, módulos `eventingestion`/`eventnormalization` |
| 5 | Simulador e dados sintéticos | Módulo `simulation`, personagens, cenários, geração de eventos sintéticos |
| 6 | Motor de detecção | Módulo `detection`, carregador de regras YAML, avaliação das 15 regras iniciais, testes por regra |
| 7 | Motor de risco | Módulo `risk`, cálculo determinístico e explicável de pontuação de risco |
| 8 | Alertas e incidentes | Módulos `alert`, `incident`, `playbook`: ciclo de vida completo, playbooks defensivos simulados |
| 9 | Proteção de dados | Módulo `dataprotection`: identificação, tokenização, mascaramento, controle de destokenização, auditoria |
| 10 | Dashboard e laboratório visual | Páginas de frontend: Dashboard SOC, Laboratory, integração visual completa |
| 11 | Observabilidade | Actuator, Micrometer, Prometheus, Grafana, OpenTelemetry, métricas definidas na especificação |
| 12 | Testes e DevSecOps | Cobertura de testes back-end/front-end/carga, pipeline completo de GitHub Actions |
| 13 | GitHub Pages e modo demonstração | Publicação do front-end estático, DEMO_MODE completo, validação de base path/roteamento |
| 14 | Documentação, validação e entrega final | Consolidação de toda a documentação, validação end-to-end, revisão final de segurança |

### Fase 8 concluída: alertas, incidentes e playbooks

Alertas idempotentes com máquina de estados auditada, incidentes com ciclo de vida NIST,
evidências, linha do tempo e notas, 7 playbooks YAML com execução simulada e métricas do
SOC (MTTD/MTTA/MTTR). Ver [ADR-017](adr/ADR-017-alertas-incidentes-playbooks.md).

### Fase 9 concluída: proteção de dados

O módulo `dataprotection` classifica e tokeniza dados sensíveis antes da persistência e
da publicação, mascara valores para exibição e controla a destokenização por perfil,
justificativa e limite por ator, com auditoria de toda tentativa. Os testes cobrem a
ausência de dado sensível em log, auditoria, MongoDB e Kafka. Ver
[ADR-018](adr/ADR-018-protecao-de-dados-implementacao.md).

### Fase 10 concluída: dashboard e laboratório visual

O frontend ganhou o painel do SOC (KPIs, MTTD/MTTA/MTTR e distribuições, com atualização
automática), o centro de alertas com transições da máquina de estados e promoção a incidente,
a investigação de incidentes com linha do tempo, notas e playbooks simulados por fase NIST, o
laboratório que acompanha o pipeline (eventos → detecções → risco → alertas) pelo
`correlationId` e a página de proteção de dados. No modo ao vivo, tudo vem da API real, com
login JWT, renovação de token, `X-Correlation-Id` em toda chamada e estados de permissão por
perfil. Ver [ADR-007](adr/ADR-007-demo-live-mode.md) e o [README do frontend](../frontend/README.md).

### Fase 11 concluída: observabilidade

Métricas do pipeline e da plataforma no formato Prometheus, probes de liveness e
readiness (com MongoDB e Kafka), correlation ID e traces OpenTelemetry, logs estruturados
em ECS e a pilha Prometheus + Grafana (painel provisionado) + Jaeger no docker-compose.
Decisões em [ADR-019](adr/ADR-019-observabilidade.md).

### Fase 12 concluída: testes e DevSecOps

Cobertura com JaCoCo (metas por pacote nas áreas prioritárias, que falham o build), testes
unitários e de componente no frontend com Vitest, smoke E2E com Playwright, teste de carga
com k6 e os gates de segurança do RNF-09: CodeQL, gitleaks, dependency review, SBOM
CycloneDX e Trivy (dependências, Dockerfiles e imagem do backend). Ver
[Testes e DevSecOps](devsecops.md).

### Fase 13 concluída: GitHub Pages e modo demonstração

O mesmo build publicado no GitHub Pages é navegável de ponta a ponta sem backend: um
`DataGateway` com implementação de demonstração reproduz no navegador o simulador, as 15
regras, o motor de risco, as máquinas de estado de alertas e incidentes, os playbooks, as
métricas e a destokenização com trilha, sobre um histórico sintético gerado na carga. Um smoke
E2E percorre laboratório → alerta → incidente → playbook, e a lógica do motor tem cobertura
unitária no Vitest.

### Fase 14 concluída: documentação, validação e entrega final

Documentação revisada contra o código: status do README, catálogo de eventos, ADRs 017 a
019, regras de detecção (15 do pipeline, 14 detectores da auditoria de logs) e limitações
conhecidas do backend. Validação ponta a ponta feita em duas frentes: no CI, os testes de
integração com MongoDB e Kafka reais (Testcontainers) cobrem simulação → ingestão →
normalização → detecção → risco (`RiskEndToEndIntegrationTest`), pontuação de risco →
alerta → incidente → encerramento pela API (`SocOperationsIntegrationTest`, que parte de
uma mensagem em `security.risk-scores`), proteção de dados e RBAC; no
navegador, o Playwright percorre a demonstração do laboratório até a execução simulada de
um passo de playbook, em desktop e celular. Revisão final de segurança: segredo do JWT
configurável no compose e com aviso quando o padrão local está em uso, chaves de
`dataprotection` idem, gates de segredos, dependências, imagem e análise estática verdes.

### Entrega adicional: auditoria automatizada de logs e GRC

Fora da sequência original, foi entregue o módulo `logaudit`
([ADR-016](adr/ADR-016-auditoria-automatizada-de-logs.md)). Ele audita logs de firewall,
DHCP, VPN/AD, NetFlow e inventário e produz achados, matriz 5×5, KRIs e plano de ação 5W2H.
Junto vieram a [documentação de GRC](grc/README.md) e um site estático com o relatório
interativo e visualizações 3D, que antecipou parte das Fases 10, 12 e 13:

- **Fase 10:** o site foi publicado antes do dashboard; o Live Mode chegou com a conclusão da
  fase (acima).
- **Fase 13:** o GitHub Pages foi publicado com o DEMO_MODE cobrindo só a auditoria de logs;
  a conclusão da fase estendeu a demonstração a todas as páginas do SOC.

## Critérios Gerais de Conclusão de Fase (aplicam-se a todas as fases)

Uma fase só é considerada concluída quando, cumulativamente:

1. todos os itens previstos para a fase estão implementados e verificados;
2. build e testes aplicáveis passam;
3. não há TODOs, FIXMEs, placeholders, pseudocódigo ou implementação parcial;
4. a documentação relacionada está atualizada e compatível com o código;
5. os commits foram realizados com Arthur Carvalho Leite como único autor;
6. os commits foram publicados no repositório remoto e o branch local está
   sincronizado com o remoto;
7. um relatório de fase foi apresentado, seguindo o formato definido nas regras gerais
   de execução.

Limitações planejadas (ex.: ausência de integração real com Vault/KMS, ausência de
UEBA/ML) são registradas como roadmap futuro e não podem ser usadas para justificar
tarefa incompleta da fase atual — ver [Riscos Técnicos](architecture/technical-risks.md).

## Critérios Específicos por Fase (visão inicial — refinados no início de cada fase)

- **Fase 1:** projeto Maven compila; projeto Vite builda; `docker compose up` inicia
  backend, frontend, MongoDB e Kafka com health checks passando; CI executa build de
  ambos.
- **Fase 2:** login/logout funcionam; RBAC testado (acesso permitido/negado) para todos
  os perfis; bloqueio temporário testado; nenhuma senha/token em log.
- **Fase 3:** todas as coleções e índices criados; testes de persistência via
  Testcontainers; estratégia de TTL/retenção documentada e implementada onde aplicável.
- **Fase 4:** todos os tópicos criados; produtores/consumidores testados com
  Testcontainers; idempotência e dead-letter testados.
- **Fase 5:** simulador gera eventos para todos os cenários e personagens descritos na
  visão do produto; eventos publicados no Kafka no modo completo.
- **Fase 6:** as 15 regras iniciais implementadas, testadas e carregadas de YAML;
  cada alerta gerado explica regra, evidências, limite e MITRE.
- **Fase 7:** motor de risco determinístico, testado, com fatores de risco explícitos
  na resposta da API.
- **Fase 8:** ciclo de vida completo de alerta e incidente testado (todas as
  transições de estado); playbooks executáveis (simulados).
- **Fase 9:** tokenização/mascaramento testados; destokenização exige autorização e
  justificativa; testes de ausência de dado sensível em log.
- **Fase 10:** dashboard e laboratório funcionais em Live Mode, com dados reais do
  backend.
- **Fase 11:** métricas expostas e coletadas por Prometheus; dashboards Grafana
  provisionados; health/readiness/liveness funcionando.
- **Fase 12:** pipeline de CI completo, com todos os gates de segurança definidos na
  especificação; metas mínimas de cobertura atingidas nas áreas prioritárias.
- **Fase 13:** GitHub Pages publicado, DEMO_MODE navegável de ponta a ponta sem
  backend.
- **Fase 14:** toda a documentação revisada e consistente; validação end-to-end final;
  relatório de entrega.

## Documentos Relacionados

- [Planejamento da Fase 1](phase-1-plan.md)
- [Checklist de Conclusão da Fase 0](phase-0-completion-checklist.md)
- [Riscos Técnicos](architecture/technical-risks.md)
