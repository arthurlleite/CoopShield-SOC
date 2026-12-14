# ADR-017: Alertas, Incidentes e Playbooks Simulados

- **Status:** Aceito
- **Data:** 2026-12-14

## Contexto

A Fase 8 fecha a cadeia de detecção iniciada nas Fases 6 e 7: `security.risk-scores`
(produzido por `risk`) ganha um consumidor real, o SOC passa a ter alertas persistentes com
ciclo de vida, incidentes com investigação (evidências, linha do tempo, notas) e playbooks
defensivos executáveis, todos simulados. Os requisitos atendidos são RF-11 (alerta com
evidências e fatores de risco), RF-12 (promover alertas a incidente), RF-13 (investigação),
RF-15 (recomendação de playbooks), RF-16 (métricas do SOC), RF-19 (auditoria), RNF-02 (sem
dado sensível em logs/eventos), RNF-03 (decisões explicáveis e determinísticas), RNF-11
(idempotência) e RNF-12 (testes de incidentes e auditoria). O critério de conclusão da fase
é "ciclo de vida completo de alerta e incidente testado (todas as transições de estado);
playbooks executáveis (simulados)".

## Decisão

### Três módulos, dependências em uma única direção

```
playbook  <-  incident  ->  alert
                 |            |
                 +--> audit <-+
```

- `playbook` não depende de nenhum módulo de domínio: catálogo YAML, recomendação e
  execução simulada de passos.
- `alert` depende apenas de `audit` (porta `AuditPort`) e consome `security.risk-scores`
  via Kafka, com cópia local da mensagem (mesmo padrão de ADR-013).
- `incident` depende de `alert` e de `playbook`, mas **somente na camada de
  infraestrutura**: o domínio e a aplicação de `incident` declaram as portas
  `LinkedAlertsPort` e `PlaybookPort` com tipos próprios (`AlertSnapshot`,
  `LinkedAlertStatus`, `RecommendedPlaybook`, `SimulatedPlaybookStep`), e os adaptadores
  `AlertServiceLinkedAlertsAdapter` e `CatalogPlaybookAdapter` traduzem tipos e exceções.
  Não há ciclo de compilação: `alert` nunca conhece `incident` — a promoção e a resolução
  de alertas são chamadas *de* `incident` *para* o serviço de aplicação de `alert`.
  `LinkedAlertStatus` espelha `AlertStatus` por nome; um teste falha se um estado novo for
  criado em `alert` sem correspondente.

Alternativa rejeitada: `alert` publicar/consumir eventos de incidente via Kafka para
manter os módulos totalmente desacoplados. A promoção precisa ser síncrona (o analista
recebe 409 imediatamente se um alerta não pode ser promovido) e as duas coleções
pertencem ao mesmo processo; a porta síncrona é mais simples e testável.

### `security.risk-scores` passa a carregar evidências e instante da detecção

`RiskAssessmentMessage` (Fase 7) foi estendida de forma compatível — apenas campos novos:
`mitreTechnique`, `recommendedPlaybook`, `evidenceEventIds` e `detectedAt`, todos já
presentes na correspondência recebida por `risk` e simplesmente repassados. Sem isso, o
alerta não teria evidências (RF-11) nem o instante da detecção para o MTTD. O consumidor
de `alert` aceita mensagens antigas: sem evidências vira lista vazia e sem `detectedAt` usa
`computedAt`. A ADR-015 rejeitou reabrir o contrato da Fase 6 (`security.detection-alerts`)
— este contrato não foi alterado.

### Alerta: criação idempotente e prioridade por faixas fixas

Cada pontuação gera no máximo um alerta por `matchId` (índice único
`alerts_matchId_unique`, além de `assessmentId` único). `AlertService.ingest` consulta por
`matchId` e, numa corrida entre consumidores, a inserção duplicada é rejeitada pelo índice
e o alerta vencedor é devolvido — entregas duplicadas do Kafka não criam alertas
duplicados (RNF-11). Os índices são criados explicitamente na inicialização
(`AlertMongoIndexes`, `IncidentMongoIndexes`), sem depender de
`spring.data.mongodb.auto-index-creation`.

Prioridade derivada da pontuação final (0–100), determinística: **P1** 80–100, **P2**
60–79, **P3** 40–59, **P4** 0–39.

### Máquina de estados do alerta

| De | Para | Observação |
|---|---|---|
| `NEW` | `ACKNOWLEDGED` | todo alerta é reconhecido antes de qualquer decisão (torna o MTTA mensurável) |
| `ACKNOWLEDGED` | `IN_TRIAGE`, `ESCALATED`, `FALSE_POSITIVE` | |
| `IN_TRIAGE` | `ESCALATED`, `RESOLVED`, `FALSE_POSITIVE` | |
| `ESCALATED` | `RESOLVED` | somente pelo encerramento do incidente |
| `RESOLVED` | `IN_TRIAGE` | reabertura |
| `FALSE_POSITIVE` | `IN_TRIAGE` | reabertura |

- Qualquer outra transição é rejeitada (`IllegalAlertTransitionException` → HTTP 409).
- Entrar ou sair de `ESCALATED` nunca é transição manual: entra-se pela promoção a
  incidente e sai-se pelo encerramento do incidente.
- Encerrar (`RESOLVED`/`FALSE_POSITIVE`) ou reabrir exige justificativa (HTTP 400 sem ela).
- Atribuição só enquanto o alerta está ativo (`NEW`, `ACKNOWLEDGED`, `IN_TRIAGE`).
- Cada transição grava no histórico quem, quando, de onde, para onde e por quê; mantém
  `acknowledgedAt` (primeiro reconhecimento) e `resolvedAt` (limpo na reabertura).

### Ciclo de vida do incidente (NIST SP 800-61)

| De | Para | Regra |
|---|---|---|
| `OPEN` | `INVESTIGATING` | |
| `INVESTIGATING` | `CONTAINED` | registra `containedAt` |
| `INVESTIGATING` | `CLOSED` | apenas `FALSE_POSITIVE` ou `BENIGN_POSITIVE` |
| `CONTAINED` | `ERADICATED` | |
| `ERADICATED` | `RECOVERED` | |
| `RECOVERED` | `CLOSED` | apenas `TRUE_POSITIVE` |
| `CLOSED` | — | terminal |

- Encerrar exige `classification` e `resolutionSummary`. Um verdadeiro positivo não pode
  pular contenção, erradicação e recuperação; um incidente que passou por elas foi real.
- `CLOSED` é terminal (sem reabertura): atividade nova gera um novo incidente, o que
  preserva o MTTR e a trilha de auditoria. Notas continuam permitidas após o
  encerramento (lições aprendidas — fase pós-incidente).
- Encerrar um incidente `CRITICAL` exige o perfil `SOC_MANAGER` (aprovação de
  encerramentos — [Perfis e Permissões](../architecture/roles-permissions.md)); o analista
  encerra os demais. A negativa responde 403 e é auditada como `AUTHORIZATION_DENIED`.
- Ao encerrar, os alertas ainda `ESCALATED` para o incidente passam a `RESOLVED`.
- Promoção: 1 a 50 alertas, todos `ACKNOWLEDGED` ou `IN_TRIAGE`. Severidade = maior
  severidade dos alertas; cada alerta e cada evento de evidência viram uma evidência; o
  título padrão usa a regra do alerta mais severo.

Sem transações multi-documento: a promoção valida todos os alertas antes de gravar
qualquer coisa, grava o incidente e só então marca os alertas. Uma falha entre os dois
passos (queda do processo) deixaria o incidente gravado com alertas ainda não escalados —
limitação aceita para o MVP de instância única; ambos os documentos têm controle de
concorrência otimista (`@Version`, HTTP 409 em conflito).

### Linha do tempo, notas e evidências no próprio documento do incidente

Linha do tempo (entradas automáticas para toda ação + notas do analista), evidências e
execuções de playbook são subdocumentos de `incidents`. A coleção `investigation_notes`
prevista na ADR-012 não foi criada: o volume por incidente é pequeno, a leitura do
Incident Workspace vira uma única consulta e a imutabilidade das entradas é garantida
pelo domínio (somente acréscimo).

### Playbooks em YAML, validados na inicialização

Sete playbooks em `backend/playbook/src/main/resources/playbooks/*.yaml`, um por família
de cenário do [catálogo de regras](../detection-rules/catalog.md), usando exatamente os
identificadores já referenciados por `recommendedPlaybook` nas regras:

| Playbook | Regras |
|---|---|
| `playbook-conta-possivelmente-comprometida` | RULE-001, 002, 004, 011, 015 |
| `playbook-forca-bruta-credenciais` | RULE-001, 011 |
| `playbook-dispositivo-desconhecido` | RULE-003, 015 |
| `playbook-abuso-de-privilegio` | RULE-005, 006, 009, 012, 013, 014 |
| `playbook-exportacao-anormal` | RULE-007, 008 |
| `playbook-vazamento-de-dado` | RULE-010 |
| `playbook-ameaca-interna` | RULE-002, 007, 008, 013 |

Schema: `id`, `name`, `description`, `scenario`, `version`, `mitreTechniques`,
`applicableRuleIds` e `steps` (`id`, `order`, `phase` NIST, `actionType`, `title`,
`description`). `actionType` `MANUAL_CHECKLIST` é item de checklist; os demais
(`BLOCK_ACCOUNT`, `REVOKE_SESSIONS`, `FORCE_CREDENTIAL_RESET`, `ISOLATE_DEVICE`,
`REVOKE_PRIVILEGES`, `SUSPEND_DATA_EXPORT`, `BLOCK_NETWORK_SOURCE`, `COLLECT_EVIDENCE`,
`NOTIFY_STAKEHOLDERS`) são ações automatizadas **simuladas**. Validação na carga (falha
rápida, a aplicação não sobe): campo desconhecido, identificadores fora do padrão, regra
fora de `RULE-NNN`, passos repetidos, ordem diferente de 1..n e fases fora da ordem NIST.
Um teste do módulo `app` garante que toda regra aponta para um playbook existente que a
cobre. A coleção `playbooks` da ADR-012 também não foi criada: o catálogo é versionado
com o código e somente leitura.

**Recomendação (RF-15)**, determinística: playbooks que cobrem ao menos uma regra do
incidente ou foram indicados pelas regras dos alertas, ordenados por (1) número de regras
cobertas, (2) número de indicações e (3) identificador. Cada recomendação traz a
justificativa textual.

**Execução**: executar um passo num incidente (estados `INVESTIGATING` a `RECOVERED`, no
máximo uma vez por passo) **não executa nada real**. O resultado (`simulated: true`,
texto iniciado por `[SIMULADO]` ou `[CHECKLIST]`) é registrado na linha do tempo, na
auditoria e em `security.incidents`.

### Auditoria e eventos sem texto livre

Novos tipos em `AuditEventType`: `ALERT_STATUS_CHANGED`, `ALERT_ASSIGNED`,
`INCIDENT_CREATED`, `INCIDENT_STATUS_CHANGED`, `INCIDENT_CLOSED`, `INCIDENT_ASSIGNED`,
`INCIDENT_NOTE_ADDED`, `INCIDENT_EVIDENCE_ADDED`, `PLAYBOOK_STEP_EXECUTED`. Os detalhes
trazem apenas identificadores e estados. Justificativas, notas e resumos de encerramento
podem conter algo que o analista digitou e ficam somente no documento do alerta/incidente
— nunca na trilha de auditoria nem no Kafka (RNF-02). O ator é sempre o usuário do JWT.

`security.incidents` (3 partições, chave `incidentId`, ordem garantida por incidente)
recebe `INCIDENT_CREATED`, `INCIDENT_STATUS_CHANGED`, `INCIDENT_CLOSED`,
`INCIDENT_ASSIGNED`, `INCIDENT_NOTE_ADDED`, `INCIDENT_EVIDENCE_ADDED` e
`PLAYBOOK_STEP_EXECUTED`.

### Métricas do SOC no módulo `incident`

`GET /api/v1/soc/metrics` é calculado por `SocMetricsCalculator` (domínio de
`incident`, puro e determinístico), porque `incident` é o único módulo que já enxerga
alertas (pela porta) e incidentes; colocá-lo em `app` exigiria lógica de domínio fora dos
módulos. Definições, em segundos inteiros (média e mediana truncadas, intervalos negativos
contam como zero):

- **MTTD**: `detectedAt` (instante em que a regra disparou) → `createdAt` do alerta. O
  instante original do evento não é propagado pelos contratos Kafka, então o MTTD mede a
  latência detecção → alerta disponível no SOC, e não ocorrência → detecção.
- **MTTA**: `createdAt` → `acknowledgedAt` do alerta.
- **MTTR**: `createdAt` → `closedAt` do incidente.

Contagens: alertas ativos por status e severidade, alertas por status, incidentes abertos
por severidade, incidentes por status e incidentes críticos abertos. Os mapas trazem todas
as chaves do enum, em ordem estável. O cálculo lê as coleções inteiras, o que é aceitável
para o volume sintético do MVP. Uma agregação no MongoDB fica no roadmap futuro.

### Autorização

`/api/v1/soc/**` já era restrito a `SOC_ANALYST`/`SOC_MANAGER` desde a Fase 2; os
controladores repetem a regra com `@PreAuthorize` (defesa em profundidade). A única
exceção nova é `GET /api/v1/soc/metrics`, liberado também ao `AUDITOR` ("Visualizar
dashboard SOC — somente leitura" na matriz de permissões).

## Consequências

- `security.risk-scores` passa a ter consumidor real; `security.incidents` passa a
  existir, com produtor real e sem consumidor (mesmo padrão já aceito para os tópicos das
  Fases 6 e 7).
- Erros da API: 400 (validação, justificativa ausente), 403 (encerramento crítico sem
  `SOC_MANAGER`), 404 (id inexistente ou mal formado, alerta/playbook inexistente), 409
  (transição ilegal, alerta não promovível, passo já executado, alteração concorrente).
- Limitações conhecidas: sem transação entre `incidents` e `alerts`; métricas por varredura
  completa; reabertura de incidente não suportada por decisão; nenhuma ação de resposta é
  real.

## Referências

- [ADR-009: Arquitetura Hexagonal](ADR-009-arquitetura-hexagonal.md)
- [ADR-012: MongoDB Real na Fase 3](ADR-012-mongodb-real-fase-3.md)
- [ADR-013: Pipeline de Ingestão e Normalização](ADR-013-pipeline-ingestao-normalizacao.md)
- [ADR-015: Motor de Risco](ADR-015-motor-de-risco.md)
- [Catálogo de Eventos](../event-catalog/events.md)
- [Perfis e Permissões](../architecture/roles-permissions.md)
- NIST SP 800-61 Rev. 2 — Computer Security Incident Handling Guide
