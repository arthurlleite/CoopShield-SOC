# Catálogo Inicial de Eventos — CoopShield SOC

> **Aviso:** Todos os eventos descritos neste catálogo são sintéticos, gerados pelo
> simulador do próprio projeto para fins educacionais e de demonstração.

## 1. Modelo Normalizado de Evento

Todo evento, após passar pelo módulo `eventnormalization`, segue o envelope comum:

```json
{
  "eventId": "uuid",
  "eventVersion": "1.0",
  "eventType": "authentication.login.failure",
  "timestamp": "2026-08-05T14:32:10Z",
  "source": "identity-service",
  "actor": {
    "userId": "synthetic-user-id",
    "role": "EMPLOYEE",
    "unit": "synthetic-branch-001"
  },
  "target": {
    "resourceType": "account",
    "resourceId": "synthetic-account-id"
  },
  "action": "LOGIN",
  "outcome": "FAILURE",
  "device": {
    "deviceId": "synthetic-device-id",
    "known": false
  },
  "networkContext": {
    "ipHash": "hashed-ip",
    "geo": "synthetic-region"
  },
  "dataClassification": "SENSITIVE",
  "correlationId": "uuid",
  "metadata": {}
}
```

Regras do envelope:

- `eventId` é único e imutável; o evento não é alterado após persistido — correções
  geram um novo evento com `eventVersion` incrementada e referência ao anterior.
- `correlationId` conecta eventos relacionados na mesma jornada (ex.: uma sessão).
- `dataClassification` indica o nível do dado sensível que o evento continha antes da
  tokenização. Desde a Fase 9 é calculada pelo módulo `dataprotection`: o maior nível
  entre os campos sensíveis encontrados, com piso `INTERNAL` (evento sem dado sensível).
  `RESTRICTED`: CPF, cartão, conta bancária, chave PIX; `SENSITIVE`: e-mail, telefone,
  nome de pessoa, CNPJ, agência; `INTERNAL`: IP. Ver
  [ADR-018](../adr/ADR-018-protecao-de-dados-implementacao.md).
- Campos sensíveis nunca aparecem em texto puro neste envelope. Antes de qualquer
  persistência em `security_events` ou publicação em `security.normalized-events`, a
  normalização envia `actor.userId`, `actor.unit`, `target.resourceId`,
  `device.deviceId` e todo `metadata.*` ao módulo `dataprotection`, que troca cada valor
  sensível (identificado pelo nome do campo ou pelo formato do valor) por um token
  determinístico no formato `tok_<tipo>_<32 caracteres>` — ex.: `tok_cpf_…`,
  `tok_email_…`, `tok_card_…`, `tok_phone_…`, `tok_acct_…`, `tok_agency_…`, `tok_pix_…`,
  `tok_name_…`, `tok_cnpj_…`, `tok_ip_…`. O mesmo valor gera sempre o mesmo token, o que
  preserva a correlação entre eventos; o valor original fica apenas cifrado no cofre
  `token_vault` e só volta em claro por destokenização autorizada, justificada e
  auditada. Campos não sensíveis (ex.: `hourOfDay`, `httpStatus`, `recordCount`) seguem
  inalterados.
- O endereço IP de origem chega à ingestão em texto puro e é irreversivelmente
  transformado em `networkContext.ipHash` (SHA-256) pela normalização desde a Fase 4.

Exemplo de `metadata` antes e depois da proteção:

```json
{ "customerCpf": "529.982.247-25", "customerEmail": "ana@example.com", "recordCount": "1" }
{ "customerCpf": "tok_cpf_Xb3…", "customerEmail": "tok_email_9Qa…", "recordCount": "1" }
```

## 2. Tipos de Evento Iniciais

| `eventType` | Categoria | Descrição |
|---|---|---|
| `authentication.login.success` | Autenticação | Login bem-sucedido |
| `authentication.login.failure` | Autenticação | Falha de login |
| `authentication.logout` | Autenticação | Encerramento de sessão |
| `authentication.mfa.failure` | Autenticação | Falha de segundo fator (fictício) |
| `authorization.access.denied` | Autorização | Tentativa de acesso negada por perfil |
| `authorization.access.granted` | Autorização | Acesso concedido a recurso protegido |
| `data.access.query` | Acesso a dados | Consulta a registro de cliente/cooperado fictício |
| `data.access.export` | Acesso a dados | Exportação de dados fictícios |
| `data.access.sensitive.exposure` | Acesso a dados | Dado sensível detectado em texto puro (violação de política) |
| `api.request.received` | API | Requisição recebida em endpoint monitorado |
| `api.response.error` | API | Resposta HTTP de erro (401/403/5xx) |
| `device.recognized` | Dispositivo | Dispositivo reconhecido na linha de base do usuário |
| `device.unrecognized` | Dispositivo | Dispositivo não reconhecido |
| `admin.permission.changed` | Administração | Alteração de permissão de usuário fictício |
| `admin.account.created` | Administração | Criação de conta/usuário fictício |
| `admin.account.disabled` | Administração | Desativação de conta fictícia |
| `financial.transaction.simulated` | Financeiro fictício | Transação fictícia simulada para fins de cenário |

## 3. Tópicos Kafka

| Tópico | Propósito | Status |
|--------|-----------|--------|
| `security.raw-events` | Eventos brutos recebidos, antes de validação/normalização | Real desde a Fase 4 |
| `security.normalized-events` | Eventos normalizados, prontos para detecção | Real desde a Fase 4 |
| `security.dead-letter` | Eventos que falharam validação/processamento após as tentativas de retry | Real desde a Fase 4 |
| `security.data-policy-violations` | Violações de política de dados (ex.: dado sensível em texto puro) | Criado na Fase 9 (`dataprotection`) |
| `security.detection-alerts` | Correspondências de regra explicáveis (regra, evidências, MITRE, limite) | Real desde a Fase 6 (produtor `detection`, consumidor `risk` desde a Fase 7) |
| `security.risk-scores` | Pontuação de risco final (0–100) com os quatro fatores explícitos, evidências, técnica MITRE e playbook indicado | Real desde a Fase 7 (produtor `risk`, consumidor `alert` desde a Fase 8) |
| `security.incidents` | Eventos de ciclo de vida de incidentes (chave `incidentId`) | Real desde a Fase 8 (produtor `incident`; métricas consumidas por `observability` desde a Fase 11) |
| `security.audit-events` | Eventos de auditoria (ações privilegiadas, destokenização) | Sem fase associada ainda; `audit` persiste em MongoDB desde a Fase 3 (ver [ADR-012](../adr/ADR-012-mongodb-real-fase-3.md)); destokenizações (`DETOKENIZATION_GRANTED`/`DETOKENIZATION_DENIED`) são auditadas em `audit_logs` desde a Fase 9 |

Ver [ADR-013](../adr/ADR-013-pipeline-ingestao-normalizacao.md) para a justificativa de
criar apenas os tópicos com produtor/consumidor real em cada fase.

## 4. Garantias de Processamento

- **Idempotência:** consumidores utilizam `eventId` para deduplicação; reprocessar o
  mesmo evento não gera efeitos colaterais duplicados (ex.: alertas duplicados).
- **Retry e Dead Letter:** falhas transitórias são reprocessadas com backoff; falhas
  persistentes são direcionadas a `security.dead-letter` com o motivo da falha.
- **Versionamento de schema:** `eventVersion` permite evolução compatível dos eventos
  sem quebrar consumidores existentes.
- **Rastreabilidade:** todo evento carrega `correlationId`, permitindo reconstruir a
  jornada completa (ingestão → normalização → detecção → alerta → incidente).

## 5. Ingestão (Fase 4)

`POST /api/v1/events` (autenticado) recebe um evento bruto, valida os campos
obrigatórios (`eventType`, `source`, `actorUserId`, `actorRole`, `targetResourceType`,
`targetResourceId`, `action`, `outcome`, `deviceId`, `sourceIp`), aplica valores padrão
aos campos opcionais ausentes (`eventId`, `eventVersion`, `timestamp`,
`correlationId`) e publica em `security.raw-events`. Retorna `202 Accepted` com
`eventId`/`correlationId`, ou `400 Bad Request` com a lista de violações. Ver
[backend/README.md](../../backend/README.md) para exemplos de requisição e
[ADR-013](../adr/ADR-013-pipeline-ingestao-normalizacao.md) para o desenho completo do
pipeline (por que ingestão e normalização não compartilham tipos Java, hashing de IP,
idempotência, dead-letter).

## 6. Alertas e Incidentes (Fase 8)

**`security.risk-scores`** — a partir da Fase 8 a mensagem também carrega
`mitreTechnique`, `recommendedPlaybook`, `evidenceEventIds` (identificadores dos eventos
que dispararam a regra) e `detectedAt` (instante da detecção, base do MTTD). Os campos
foram apenas acrescentados; o consumidor `alert` (grupo `alert`) aceita mensagens sem
eles. Cada `matchId` gera no máximo um alerta: reentregas não duplicam alertas (índice
único em `alerts.matchId`).

**`security.incidents`** — publicado pelo módulo `incident` a cada mudança no incidente,
com a chave `incidentId` (ordem garantida por incidente):

```json
{
  "eventId": "6b3f…",
  "eventType": "INCIDENT_STATUS_CHANGED",
  "incidentId": "0d41…",
  "title": "Incidente: Força bruta seguida de login bem-sucedido",
  "severity": "HIGH",
  "status": "CONTAINED",
  "previousStatus": "INVESTIGATING",
  "classification": null,
  "alertIds": ["9a7c…"],
  "ruleIds": ["RULE-001"],
  "correlationIds": ["corr-…"],
  "recommendedPlaybookId": "playbook-conta-possivelmente-comprometida",
  "assignee": "analyst",
  "actor": "analyst",
  "occurredAt": "2026-12-14T12:00:00Z"
}
```

`eventType`: `INCIDENT_CREATED`, `INCIDENT_STATUS_CHANGED`, `INCIDENT_CLOSED`,
`INCIDENT_ASSIGNED`, `INCIDENT_NOTE_ADDED`, `INCIDENT_EVIDENCE_ADDED` ou
`PLAYBOOK_STEP_EXECUTED`. Notas, justificativas e resumos de encerramento nunca são
publicados — ficam somente no documento do incidente. Ver
[ADR-017](../adr/ADR-017-alertas-incidentes-playbooks.md).

## Documentos Relacionados

- [Catálogo de Regras de Detecção](../detection-rules/catalog.md)
- [Arquitetura](../architecture/overview.md)
