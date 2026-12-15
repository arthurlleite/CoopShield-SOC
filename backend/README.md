# CoopShield SOC — Backend

> Projeto independente, educacional e de portfólio. Todos os dados, usuários, eventos,
> transações e incidentes processados são sintéticos.

Backend Java 21 / Spring Boot do CoopShield SOC, estruturado como monólito modular
orientado a eventos (ver [docs/architecture/overview.md](../docs/architecture/overview.md)
e [ADR-001](../docs/adr/ADR-001-monolito-modular.md)/[ADR-009](../docs/adr/ADR-009-arquitetura-hexagonal.md)).

## Estrutura do Reactor Maven

```
backend/
├── pom.xml              (parent — gerencia versões e módulos)
├── sharedkernel/        (tipos e contratos comuns: EventEnvelope, EventId, CorrelationId)
├── identity/
├── accesscontrol/
├── eventingestion/
├── eventnormalization/
├── dataprotection/
├── detection/
├── risk/
├── alert/
├── incident/
├── playbook/
├── audit/
├── observability/
├── simulation/
├── logaudit/          (auditoria automatizada de logs - ADR-016)
└── app/                 (aplicação Spring Boot executável — ponto de entrada)
```

Cada módulo de domínio segue arquitetura hexagonal internamente
(`domain` / `application` / `infrastructure`). Além de `sharedkernel`, os módulos
`identity`, `accesscontrol`, `audit`, `eventingestion`, `eventnormalization`,
`simulation`, `detection`, `risk`, `alert`, `incident`, `playbook` e `logaudit` já possuem
lógica real (autenticação, RBAC, persistência em MongoDB, trilha de auditoria, o pipeline
de ingestão/normalização de eventos, o laboratório de simulação, os motores de detecção e
de risco, alertas, incidentes e playbooks simulados e a auditoria automatizada de logs — ver as seções correspondentes abaixo); os demais módulos ainda têm apenas o
esqueleto de pacotes documentado, pronto para receber a implementação funcional das
fases seguintes (ver [docs/roadmap.md](../docs/roadmap.md)).

## Pré-requisitos

- Java 21 (testado com Eclipse Temurin 21.0.12).
- Maven 3.9+ (ou utilize o wrapper, quando disponível).
- Docker (necessário para o MongoDB/Kafka locais via Docker Compose e para os testes de
  integração com Testcontainers — ver [ADR-012](../docs/adr/ADR-012-mongodb-real-fase-3.md)
  e [ADR-013](../docs/adr/ADR-013-pipeline-ingestao-normalizacao.md)).

## Executar Localmente

O backend precisa de um MongoDB e um Kafka acessíveis para subir (o seeder de usuários
sintéticos grava no banco na inicialização, e o pipeline de eventos depende de Kafka
estar no ar). Suba MongoDB e Kafka do Docker Compose antes do backend:

```bash
cd infrastructure
cp .env.example .env   # apenas na primeira vez
docker compose up -d mongodb kafka

cd ../backend
mvn spring-boot:run -pl app -am -Dspring-boot.run.profiles=local
```

O perfil `local` aponta, por padrão, para `mongodb://localhost:27017` e
`localhost:9092` (Kafka), com as credenciais sintéticas de
`infrastructure/.env.example` (ver `application-local.yml`); sobrescreva com
`SPRING_DATA_MONGODB_URI`/`SPRING_KAFKA_BOOTSTRAP_SERVERS` se necessário.

A aplicação sobe em `http://localhost:8080`, com:

- Health check: `GET /actuator/health` (probes: `/actuator/health/liveness` e `/actuator/health/readiness`)
- Documentação OpenAPI: `GET /v3/api-docs`
- Swagger UI: `GET /swagger-ui.html`
- Autenticação: `POST /api/v1/auth/login`, `/refresh`, `/logout` (ver abaixo)
- Ingestão de eventos: `POST /api/v1/events` (autenticado — ver "Ingestão e
  Normalização de Eventos" abaixo)

## Autenticação e Autorização (Fase 2)

O backend expõe autenticação por JWT de curta duração + refresh token opaco
rotacionado a cada uso, com bloqueio temporário após tentativas repetidas e
autorização por perfil (RBAC), conforme
[docs/architecture/roles-permissions.md](../docs/architecture/roles-permissions.md).
A persistência de usuários, refresh tokens e auditoria é real em MongoDB desde a
Fase 3 (ver seção "Persistência" abaixo e [ADR-012](../docs/adr/ADR-012-mongodb-real-fase-3.md));
o desenho original de autenticação/RBAC foi provado com adaptadores em memória na
Fase 2 ([ADR-011](../docs/adr/ADR-011-persistencia-em-memoria-fase-2.md)), sem alterar
domínio ou casos de uso ao trocar o adaptador.

### Usuários sintéticos (semeados na inicialização)

Um usuário sintético por perfil é criado automaticamente ao subir a aplicação, todos
com a mesma senha sintética `Synthetic#Pass123` (apenas para uso local/demonstrativo —
nunca representa uma credencial real):

`synthetic-soc-analyst-01`, `synthetic-soc-manager-01`, `synthetic-employee-01`,
`synthetic-branch-manager-01`, `synthetic-it-admin-01`, `synthetic-auditor-01`.

### Fluxo de exemplo (curl)

```bash
# Login
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"synthetic-soc-analyst-01","password":"Synthetic#Pass123"}'

# Consultar a própria identidade (necessita do accessToken retornado acima)
curl -s http://localhost:8080/api/v1/me -H "Authorization: Bearer <accessToken>"

# Renovar (rotaciona o refresh token; o antigo deixa de ser valido)
curl -s -X POST http://localhost:8080/api/v1/auth/refresh \
  -H "Content-Type: application/json" -d '{"refreshToken":"<refreshToken>"}'

# Logout (revoga o refresh token)
curl -s -X POST http://localhost:8080/api/v1/auth/logout \
  -H "Content-Type: application/json" -d '{"refreshToken":"<refreshToken>"}'
```

### Regras de autorização por rota

| Prefixo | Perfis permitidos |
|---------|--------------------|
| `/api/v1/auth/**`, `/actuator/health`, `/v3/api-docs/**`, `/swagger-ui/**` | Público |
| `/actuator/prometheus` | Público, mas só exposto no perfil `docker`, na porta de gerenciamento interna `9091` (não publicada no host) |
| `/api/v1/admin/**` | `IT_ADMIN` |
| `/api/v1/audit/log-audits/**` (auditoria automatizada de logs) | `AUDITOR`, `SOC_MANAGER` |
| `/api/v1/audit/**` | `AUDITOR` |
| `GET /api/v1/soc/metrics` | `SOC_ANALYST`, `SOC_MANAGER`, `AUDITOR` |
| `/api/v1/soc/**` | `SOC_ANALYST`, `SOC_MANAGER` |
| `GET /api/v1/data-protection/detokenizations` | `AUDITOR`, `SOC_MANAGER` |
| `/api/v1/data-protection/**` (destokenização, classificação) | `SOC_ANALYST`, `SOC_MANAGER`, `AUDITOR` |
| qualquer outra rota | Qualquer usuário autenticado |

O prefixo `/api/v1/admin` ainda não tem controladores de negócio (os de `/api/v1/soc`
chegaram na Fase 8); a regra de autorização já está em
vigor e é validada nos testes de integração pela distinção entre 403 (bloqueado pelo
perfil) e 404 (autorizado, mas sem endpoint ainda).

### Segurança das credenciais

- Falha de credenciais e conta bloqueada retornam a **mesma resposta HTTP genérica**
  (401, `invalid_credentials`), para não permitir enumeração de usuários nem revelar
  o estado de bloqueio a um observador externo. A distinção fica registrada apenas na
  auditoria interna (`AUTHENTICATION_FAILURE` vs. `ACCOUNT_LOCKED`).
- Senhas são armazenadas com BCrypt; refresh tokens são armazenados como hash SHA-256
  do segredo (nunca em texto puro), conforme
  [ADR-004](../docs/adr/ADR-004-tokenizacao.md).
- Nenhuma senha, hash ou token é registrado em log.

### Propriedades de configuração

| Propriedade | Padrão | Descrição |
|---|---|---|
| `coopshield.security.jwt.secret` | chave sintética local | Chave HS256 (sobrescrever via variável de ambiente fora do uso local) |
| `coopshield.security.jwt.access-token-ttl` | `PT15M` | Duração do access token |
| `coopshield.security.lockout.max-failed-attempts` | `5` | Tentativas antes do bloqueio |
| `coopshield.security.lockout.lockout-duration` | `PT15M` | Duração do bloqueio temporário |
| `coopshield.security.lockout.refresh-token-ttl` | `P7D` | Duração do refresh token |

## Persistência (Fase 3)

Os módulos `identity` e `audit` persistem em MongoDB real através de adaptadores que
implementam as portas de aplicação já existentes desde a Fase 2, sem alterar domínio ou
casos de uso (ver [ADR-012](../docs/adr/ADR-012-mongodb-real-fase-3.md)):

| Coleção | Módulo | Índices |
|---|---|---|
| `users` | `identity` | `username` (único) |
| `refresh_tokens` | `identity` | `userId`; `expiresAt` (TTL — expurgo automático de tokens expirados) |
| `audit_logs` | `audit` | `eventType`, `actor`, `timestamp` (sem TTL — retenção indefinida no MVP) |

As demais coleções previstas no produto completo (`detection_rules`, `protected_data`,
`user_baselines`, `devices`) serão
criadas nas fases em que seus módulos de domínio forem implementados (ver tabela de
fases em ADR-012), reaplicando o mesmo padrão de adaptador. `security_events`
(Fase 4), `simulation_runs` (Fase 5), `alerts` e `incidents` (Fase 8) já existem — ver
seções abaixo; `playbooks` não é criada (catálogo YAML em memória, ver ADR-017).

## Ingestão e Normalização de Eventos (Fase 4)

`eventingestion` recebe eventos sintéticos brutos, valida os campos obrigatórios e
publica em `security.raw-events`. `eventnormalization` consome esse tópico, transforma
o IP de origem em hash SHA-256 (nunca fica em texto puro em nenhum tópico/coleção a
partir daí), atribui uma classificação de dados provisória (`INTERNAL`, até o módulo
`dataprotection` da Fase 9 assumir essa responsabilidade), persiste de forma idempotente
na coleção `security_events` e publica em `security.normalized-events`. Mensagens que
falham a normalização (campo obrigatório ausente, JSON inválido) vão para
`security.dead-letter`. Ver [ADR-013](../docs/adr/ADR-013-pipeline-ingestao-normalizacao.md)
para o desenho completo.

### Fluxo de exemplo (curl)

```bash
curl -s -X POST http://localhost:8080/api/v1/events \
  -H "Content-Type: application/json" -H "Authorization: Bearer <accessToken>" \
  -d '{
    "eventType": "authentication.login.failure",
    "source": "identity-service",
    "actorUserId": "synthetic-user-01",
    "actorRole": "EMPLOYEE",
    "targetResourceType": "account",
    "targetResourceId": "synthetic-account-01",
    "action": "LOGIN",
    "outcome": "FAILURE",
    "deviceId": "synthetic-device-01",
    "deviceKnown": false,
    "sourceIp": "203.0.113.10"
  }'
# => 202 Accepted, corpo: {"eventId": "...", "correlationId": "..."}
```

`eventId`, `eventVersion`, `timestamp` e `correlationId` são opcionais — valores padrão
são gerados quando ausentes. Campos obrigatórios ausentes retornam `400 Bad Request`
com a lista de violações.

## Laboratório de Simulação (Fase 5)

O módulo `simulation` gera tráfego sintético realista para os outros módulos:
seis personagens fixos (um por perfil, ver
[docs/product/personas-use-cases.md](../docs/product/personas-use-cases.md)) e doze
cenários (`normal`, `account-compromised`, `privilege-abuse`, `mass-query`,
`atypical-export`, `pii-exposed`, `admin-change`, `api-anomaly`, `atypical-auth`,
`unknown-device`, `failures-then-success`, `unauthorized-endpoint`). Uma execução
publica os eventos gerados através do **mesmo** `EventIngestionService` usado por
`POST /api/v1/events` — não existe um caminho separado ou mais permissivo para eventos
sintéticos — e todos os eventos de uma execução compartilham um `correlationId`,
permitindo reconstruir a jornada completa em `security_events` depois da normalização.
Cada execução é registrada na coleção `simulation_runs` (reservada para esta fase em
[ADR-012](../docs/adr/ADR-012-mongodb-real-fase-3.md)).

### Fluxo de exemplo (curl)

```bash
# Listar personagens e cenários disponiveis
curl -s http://localhost:8080/api/v1/simulation/characters -H "Authorization: Bearer <accessToken>"
curl -s http://localhost:8080/api/v1/simulation/scenarios -H "Authorization: Bearer <accessToken>"

# Executar o cenario de referencia da Fase 0 ("conta possivelmente comprometida")
curl -s -X POST http://localhost:8080/api/v1/simulation/runs \
  -H "Content-Type: application/json" -H "Authorization: Bearer <accessToken>" \
  -d '{"scenarioId":"account-compromised","characterId":"roberto-nogueira","eventCount":6}'
# => 202 Accepted, corpo: {"runId":"...","correlationId":"...","status":"COMPLETED",...}

# Consultar uma execucao pelo id
curl -s http://localhost:8080/api/v1/simulation/runs/<runId> -H "Authorization: Bearer <accessToken>"
```

`eventCount` é opcional (usa o padrão do cenário quando ausente) e aceito entre 1 e 100.
Qualquer usuário autenticado pode executar o laboratório, em qualquer perfil (ver
[docs/architecture/roles-permissions.md](../docs/architecture/roles-permissions.md)).
A seleção visual de personagem/cenário, velocidade e modo passo a passo chegam com o
Laboratory do frontend (Fase 10); esta fase entrega a capacidade de geração em lote no
backend.

## Motor de Detecção (Fase 6)

`detection` consome `security.normalized-events`, avalia cada evento contra as 15
regras iniciais (carregadas de YAML em `src/main/resources/detection-rules/`, ver
[docs/detection-rules/catalog.md](../docs/detection-rules/catalog.md) e
[ADR-014](../docs/adr/ADR-014-motor-de-deteccao.md)) e, quando uma regra é acionada,
persiste a correspondência explicável em `detection_matches` e publica em
`security.detection-alerts`. Sete tipos de avaliador (contagem por limite, falhas
seguidas de sucesso, sinalização de evento único, horário atípico, viagem impossível,
múltiplas contas no mesmo dispositivo, sequência de dois tipos de evento) cobrem as 15
regras; um histórico deslizante em memória, por ator e por dispositivo, alimenta as
regras que dependem de agregação.

`riskScore` de cada correspondência usa `baseRiskScore` da regra como valor
**provisório** até o motor de risco (Fase 7) calcular a pontuação final explicável.

### Fluxo de exemplo (curl)

```bash
curl -s http://localhost:8080/api/v1/detection/rules -H "Authorization: Bearer <accessToken>"
curl -s http://localhost:8080/api/v1/detection/matches -H "Authorization: Bearer <accessToken>"
curl -s "http://localhost:8080/api/v1/detection/matches?correlationId=<correlationId>" \
  -H "Authorization: Bearer <accessToken>"
```

Executar o cenário `account-compromised` do laboratório de simulação (ver seção acima)
aciona RULE-001 (múltiplas falhas seguidas de sucesso) e RULE-003 (dispositivo
desconhecido) de ponta a ponta — validado em
`DetectionEndToEndIntegrationTest` (módulo `app`).

## Motor de Risco (Fase 7)

`risk` consome `security.detection-alerts`, calcula para cada correspondência uma
pontuação final determinística (0–100) e explicável, persiste em `risk_assessments` e
publica em `security.risk-scores` (particionado por `correlationId`). A pontuação é a
soma de quatro fatores, todos devolvidos na resposta da API — ver
[ADR-015](../docs/adr/ADR-015-motor-de-risco.md):

| Fator | Contribuição |
|---|---|
| `SEVERITY` | LOW=10, MEDIUM=25, HIGH=45, CRITICAL=70 |
| `MITRE_TACTIC` | Exfiltration/Privilege Escalation=15, Credential Access=12, Persistence=10, Initial Access/Collection=8, Discovery/outras=5 |
| `VOLUME_EXCEEDANCE` | `min(15, (observado - limite) * 3)` |
| `ACTOR_RECURRENCE` | `min(15, correspondências anteriores do ator nas últimas 24h * 5)` |

### Fluxo de exemplo (curl)

```bash
curl -s http://localhost:8080/api/v1/risk/assessments -H "Authorization: Bearer <accessToken>"
curl -s "http://localhost:8080/api/v1/risk/assessments?correlationId=<correlationId>" \
  -H "Authorization: Bearer <accessToken>"
curl -s http://localhost:8080/api/v1/risk/assessments/<assessmentId> -H "Authorization: Bearer <accessToken>"
```

A cadeia simulação → ingestão → normalização → detecção → risco é validada ponta a ponta
em `RiskEndToEndIntegrationTest` (módulo `app`).

## Proteção de Dados (Fase 9)

`dataprotection` classifica e tokeniza dados sensíveis **antes** de o evento ser gravado
em `security_events` ou publicado em `security.normalized-events`. CPF e CNPJ com dígito
verificador válido, cartão que passa no Luhn, e-mail, telefone, conta, agência, chave PIX,
nome de pessoa e IP, reconhecidos pelo nome do campo ou pelo formato do valor, viram
tokens determinísticos `tok_<tipo>_<32 caracteres>` (HMAC-SHA256). O valor original fica
apenas cifrado (AES-256-GCM, IV aleatório por registro) na coleção `token_vault`. O
evento recebe a classificação real (`INTERNAL`, `SENSITIVE` ou `RESTRICTED`). Ver
[ADR-018](../docs/adr/ADR-018-protecao-de-dados-implementacao.md).

| Método e rota | Perfis | Uso |
|---|---|---|
| `POST /api/v1/data-protection/detokenize` | `SOC_ANALYST`, `SOC_MANAGER`, `AUDITOR` | Destokeniza com justificativa (mín. 20 caracteres); toda tentativa é auditada |
| `GET /api/v1/data-protection/detokenizations?actor=&limit=50` | `AUDITOR`, `SOC_MANAGER` | Histórico de destokenizações (concedidas e negadas), mais recentes primeiro |
| `POST /api/v1/data-protection/classify` | `SOC_ANALYST`, `SOC_MANAGER`, `AUDITOR` | Pré-visualização da classificação, apenas com valores mascarados (nada é gravado) |

Respostas de destokenização: `200` (concedida), `400` (`invalid_justification`,
`invalid_token`, `invalid_correlation_id`, corpo inválido), `403` (perfil), `404`
(`token_not_found`), `429` (`rate_limited`, padrão de 30 tentativas por ator por hora),
`500` (`integrity_failure`). Todas saem com `Cache-Control: no-store`. Cada tentativa gera
`DETOKENIZATION_GRANTED` ou `DETOKENIZATION_DENIED` em `audit_logs`, com ator, perfil,
token, justificativa redigida e motivo, nunca com o valor. Perfis sem permissão são
barrados no filtro de segurança e auditados como `AUTHORIZATION_DENIED`.

```bash
# Destokenizar (o token vem de security_events / da tela de investigacao)
curl -s -X POST http://localhost:8080/api/v1/data-protection/detokenize \
  -H "Authorization: Bearer <accessToken>" -H "Content-Type: application/json" \
  -d '{"token":"tok_cpf_<...>","justification":"Investigacao do incidente INC-2026-0042","correlationId":"<uuid opcional>"}'
# => {"requestId":"...","token":"tok_cpf_...","type":"CPF","value":"529.982.247-25","maskedValue":"***.982.247-**","grantedAt":"..."}
# Erro => {"error":"invalid_justification","message":"...","requestId":"..."}

# Revisao do auditor
curl -s "http://localhost:8080/api/v1/data-protection/detokenizations?limit=20" -H "Authorization: Bearer <accessToken>"
# => [{"requestId":"...","actor":"...","actorRole":"SOC_ANALYST","token":"tok_cpf_...","tokenType":"CPF",
#      "justification":"...","correlationId":null,"outcome":"GRANTED","reason":null,"requestedAt":"..."}]

# Pre-visualizar a classificacao
curl -s -X POST http://localhost:8080/api/v1/data-protection/classify \
  -H "Authorization: Bearer <accessToken>" -H "Content-Type: application/json" \
  -d '{"fields":{"cpf":"529.982.247-25","note":"4111 1111 1111 1111","hourOfDay":"03"}}'
# => {"dataClassification":"RESTRICTED","sensitiveFields":[{"path":"cpf","type":"CPF","detectedBy":"FIELD_NAME",
#      "rule":"field-name:cpf","classification":"RESTRICTED","maskedValue":"***.982.247-**"}, ...]}
```

### Chaves (variáveis de ambiente)

| Variável | Conteúdo |
|---|---|
| `COOPSHIELD_SECURITY_JWT_SECRET` | Segredo HS256 dos access tokens, no mínimo 32 bytes (`openssl rand -base64 48`); em branco, usa o segredo local público e registra aviso |
| `COOPSHIELD_DATAPROTECTION_TOKEN_KEY` | Chave HMAC dos tokens, base64, no mínimo 32 bytes |
| `COOPSHIELD_DATAPROTECTION_ENCRYPTION_KEY` | Chave AES-256 do cofre, base64, exatamente 32 bytes (diferente da anterior) |
| `COOPSHIELD_DATAPROTECTION_ENCRYPTION_KEYID` | Identificador da chave ativa, gravado em cada registro do cofre (padrão `local-dev-v1`) |

Gere cada chave com `openssl rand -base64 32`. Sem essas variáveis o backend usa chaves
locais sintéticas, que são públicas por estarem no repositório, e registra um aviso na
inicialização. Uma chave inválida, curta ou igual à outra impede a inicialização. Chaves
antigas para rotação vão em
`coopshield.dataprotection.encryption.previous-keys.<keyId>`. A política de
destokenização fica em `coopshield.dataprotection.detokenization.*`
(`min-justification-length`, `max-justification-length`, `max-requests-per-hour`).

O fluxo completo, com evento sensível, armazenamento só de tokens, destokenização auditada
e 403 para `EMPLOYEE`, é validado em `DataProtectionEndToEndIntegrationTest` (módulo
`app`).

## Alertas, Incidentes e Playbooks (Fase 8)

`alert` consome `security.risk-scores` e cria um alerta por correspondência (idempotente
por `matchId`, índice único em `alerts`), com prioridade derivada da pontuação: **P1**
80–100, **P2** 60–79, **P3** 40–59, **P4** 0–39. `incident` agrupa alertas em incidentes
(coleção `incidents`), conduz o ciclo de vida NIST, registra evidências, notas e linha do
tempo, recomenda playbooks, executa passos **simulados** e publica em
`security.incidents`. `playbook` carrega os 7 playbooks de
`playbook/src/main/resources/playbooks/*.yaml` e falha a inicialização se algum for
inválido. Toda mudança de estado é auditada (sem texto livre) — ver
[ADR-017](../docs/adr/ADR-017-alertas-incidentes-playbooks.md).

| Método e rota | Perfis | Corpo | Resposta |
|---|---|---|---|
| `GET /api/v1/soc/alerts?status=&severity=&limit=100` | `SOC_ANALYST`, `SOC_MANAGER` | — | 200, lista de alertas (mais recentes primeiro, `limit` 1–500) |
| `GET /api/v1/soc/alerts/{alertId}` | idem | — | 200 ou 404 |
| `POST /api/v1/soc/alerts/{alertId}/transitions` | idem | `{"targetStatus":"ACKNOWLEDGED","reason":null}` | 200, alerta atualizado |
| `PUT /api/v1/soc/alerts/{alertId}/assignee` | idem | `{"assignee":"synthetic-soc-analyst-01"}` | 200 |
| `POST /api/v1/soc/incidents` | idem | `{"alertIds":["…"],"title":null,"assignee":null}` | 201, incidente |
| `GET /api/v1/soc/incidents?status=&severity=&limit=100` | idem | — | 200 |
| `GET /api/v1/soc/incidents/{incidentId}` | idem | — | 200 ou 404 |
| `POST /api/v1/soc/incidents/{incidentId}/transitions` | idem | `{"targetStatus":"CLOSED","reason":"…","classification":"TRUE_POSITIVE","resolutionSummary":"…"}` | 200 |
| `PUT /api/v1/soc/incidents/{incidentId}/assignee` | idem | `{"assignee":"…"}` | 200 |
| `POST /api/v1/soc/incidents/{incidentId}/notes` | idem | `{"text":"…"}` | 201 |
| `POST /api/v1/soc/incidents/{incidentId}/evidence` | idem | `{"type":"SECURITY_EVENT","reference":"…","description":"…"}` | 201 |
| `GET /api/v1/soc/incidents/{incidentId}/playbook-recommendations` | idem | — | 200, playbooks ordenados com passos marcados `executed` |
| `POST /api/v1/soc/incidents/{incidentId}/playbook-executions` | idem | `{"playbookId":"…","stepId":"…"}` | 201, incidente com a execução simulada |
| `GET /api/v1/soc/playbooks` | idem | — | 200, catálogo |
| `GET /api/v1/soc/playbooks/{playbookId}` | idem | — | 200 ou 404 |
| `GET /api/v1/soc/playbooks/recommendations?ruleId=RULE-001&ruleId=…` | idem | — | 200 |
| `GET /api/v1/soc/metrics` | `SOC_ANALYST`, `SOC_MANAGER`, `AUDITOR` | — | 200, contagens e MTTD/MTTA/MTTR |

**Alerta:** `NEW → ACKNOWLEDGED → IN_TRIAGE → RESOLVED | FALSE_POSITIVE`, com
`ACKNOWLEDGED → FALSE_POSITIVE` e reabertura `RESOLVED | FALSE_POSITIVE → IN_TRIAGE`.
`ESCALATED` só é alcançado pela promoção a incidente e só sai para `RESOLVED` quando o
incidente é encerrado. Encerrar e reabrir exigem `reason`.

**Incidente:** `OPEN → INVESTIGATING → CONTAINED → ERADICATED → RECOVERED → CLOSED`
(`TRUE_POSITIVE`) ou `INVESTIGATING → CLOSED` (`FALSE_POSITIVE`/`BENIGN_POSITIVE`).
Encerrar exige `classification` e `resolutionSummary`; encerrar um incidente `CRITICAL`
exige `SOC_MANAGER`. `CLOSED` é terminal. Passos de playbook só podem ser executados de
`INVESTIGATING` a `RECOVERED`, uma vez cada.

**Erros:** 400 (validação, com `{"error":"invalid_request","message":"…","violations":[…]}`),
404 (identificador inexistente ou mal formado, sem corpo), 409 (`illegal_transition` ou
`concurrent_update`) e 403 (`closure_requires_manager`). As respostas sempre trazem
`allowedTransitions`, os destinos válidos a partir do estado atual.

### Fluxo de exemplo (curl)

```bash
TOKEN=<accessToken de synthetic-soc-analyst-01>
curl -s "http://localhost:8080/api/v1/soc/alerts?status=NEW" -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/v1/soc/alerts/<alertId>/transitions -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"targetStatus":"ACKNOWLEDGED"}'
curl -s -X POST http://localhost:8080/api/v1/soc/incidents -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"alertIds":["<alertId>"]}'
curl -s -X POST http://localhost:8080/api/v1/soc/incidents/<incidentId>/transitions -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"targetStatus":"INVESTIGATING"}'
curl -s http://localhost:8080/api/v1/soc/incidents/<incidentId>/playbook-recommendations -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/v1/soc/incidents/<incidentId>/playbook-executions -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"playbookId":"<playbookId>","stepId":"<stepId>"}'
curl -s http://localhost:8080/api/v1/soc/metrics -H "Authorization: Bearer $TOKEN"
```

O RBAC e o ciclo completo alerta → incidente → encerramento pela API são validados em
`SocOperationsIntegrationTest` (módulo `app`).

## Auditoria Automatizada de Logs (`logaudit`)

Recebe logs heterogêneos (firewall netfilter/iptables, DHCP, JSON Lines no padrão ECS de
VPN/AD/NetFlow e o inventário de ativos em CSV) e gera um relatório de auditoria completo.
O relatório traz 14 detectores mapeados a MITRE ATT&CK, Cyber Kill Chain, ISO/IEC
27001:2022 e NIST CSF 2.0, matriz de risco 5×5, 10 KRIs, plano de ação 5W2H, linha do
tempo e a atividade por usuário (data, hora, local, IP, porta, MAC, VLAN). Exporta em
HTML, Markdown, JSON, CSV e NDJSON ECS. Ver
[ADR-016](../docs/adr/ADR-016-auditoria-automatizada-de-logs.md).

```bash
# Gerar a auditoria do conjunto sintetico (uma intrusao completa) - perfil AUDITOR ou SOC_MANAGER
curl -s -X POST http://localhost:8080/api/v1/audit/log-audits/sample -H "Authorization: Bearer <accessToken>"

# Auditar arquivos proprios
curl -s -X POST http://localhost:8080/api/v1/audit/log-audits -H "Authorization: Bearer <accessToken>" \
  -F "files=@firewall.log" -F "files=@auth.jsonl" -F "files=@asset-inventory.csv"

# Listar e baixar
curl -s http://localhost:8080/api/v1/audit/log-audits -H "Authorization: Bearer <accessToken>"
curl -s http://localhost:8080/api/v1/audit/log-audits/<reportId>/report.html -H "Authorization: Bearer <accessToken>" -o auditoria.html
# Tambem: /report.md, /records.csv (planilha de evidencias), /records.ndjson (ECS, para SIEM)
```

**Agendamento:** com `coopshield.logaudit.schedule.enabled=true` (ligado no perfil `local`,
a cada 15 minutos), tudo o que for copiado para `./data/log-audit/inbox` é auditado. O pacote
do relatório vai para `./data/log-audit/outbox/<data>-<id>/` e os arquivos auditados são
movidos para `./data/log-audit/archive/`.

**CLI (sem Spring/MongoDB/Kafka)**, para cron, servidor de logs ou pipeline de CI. Sai com
código 2 quando há achado alto ou crítico:

```bash
cd backend && mvn -q -pl logaudit -am install -DskipTests   # instala sharedkernel e audit no repositorio local
java -cp "logaudit/target/classes:$(mvn -q -pl logaudit dependency:build-classpath -Dmdep.outputFile=/dev/stdout)" \
  com.coopshield.soc.logaudit.infrastructure.cli.LogAuditCli --input /caminho/dos/logs --output ./auditoria
# ou: --sample --write-sample-logs ./logs   (gera e audita o conjunto sintetico)
```

Os logs de exemplo e o relatório gerado a partir deles estão versionados em
[`samples/log-audit/`](../samples/log-audit/).

## Observabilidade (Fase 11)

Decisões em [ADR-019](../docs/adr/ADR-019-observabilidade.md). Com `docker compose up`
(em `infrastructure/`) sobem, além do backend:

| Serviço | Endereço | Para quê |
|---------|----------|----------|
| Grafana | http://localhost:3000 | Painel "CoopShield SOC — Operação" provisionado (login em `GRAFANA_ADMIN_USER`/`GRAFANA_ADMIN_PASSWORD` do `.env`) |
| Prometheus | http://localhost:9090 | Métricas e regras de alerta (`/alerts`) |
| Jaeger | http://localhost:16686 | Traces OpenTelemetry da API e do pipeline Kafka |

- **Métricas do pipeline:** o módulo `observability` lê os tópicos de segurança com um
  consumer group próprio e publica `coopshield_pipeline_*_total` por etapa,
  `coopshield_risk_score` e `coopshield_pipeline_last_message_seconds`. Rótulos só de
  uma lista permitida e sanitizados: ator, IP ou CPF nunca viram série no Prometheus.
- **Métricas da plataforma:** latência e status HTTP (histograma, SLO 100 ms–1 s), JVM,
  CPU, pool do MongoDB e consumidores Kafka, todas com o rótulo `application`.
- **Probes:** `liveness` só depende do estado interno; `readiness` inclui MongoDB e
  Kafka.
- **Correlação:** toda resposta traz `X-Correlation-Id` (o recebido, se for UUID válido,
  ou um novo); todo log traz `[traceId,spanId,correlationId]`. No perfil `docker` os
  logs saem em JSON ECS.
- **Traces:** definidos por `MANAGEMENT_OTLP_TRACING_ENDPOINT` (o compose aponta para o
  Jaeger) e `TRACING_SAMPLING_PROBABILITY` (padrão `1.0`).

```bash
# Dentro da rede do compose (a porta 9091 nao e publicada no host):
docker compose exec prometheus wget -qO- http://backend:9091/actuator/prometheus | grep coopshield_
```

## Build e Testes

```bash
cd backend
mvn verify
```

Isso compila todos os 17 módulos (15 de domínio + `sharedkernel` + `app`) e executa os
testes JUnit 5/Mockito/AssertJ de cada módulo: domínio, aplicação, infraestrutura, os
testes de persistência MongoDB via Testcontainers (`identity`, `audit`, `dataprotection`,
`eventnormalization`, `simulation`, `detection`, `risk`, `logaudit`), os testes do pipeline de eventos via
Kafka+MongoDB reais (`eventingestion`, `eventnormalization`, `simulation`, `detection`, `risk`,
`alert`, `incident`)
e os testes de integração de autenticação/RBAC/ingestão/simulação/detecção/risco/operações do SOC/proteção de dados/auditoria de logs no módulo
`app` (também via Testcontainers, ver `AbstractIntegrationTest`). **Docker precisa
estar em execução** para os testes de Testcontainers; sem Docker disponível, use
`mvn verify -Pno-docker` para rodar apenas os testes que não dependem de MongoDB/Kafka
reais.

O `verify` também gera a cobertura JaCoCo (por módulo em `<módulo>/target/site/jacoco` e
agregada em `app/target/site/jacoco-aggregate`) e falha se algum pacote `domain`/`application`
ficar abaixo da meta. O SBOM CycloneDX do reactor sai com
`mvn cyclonedx:makeAggregateBom` (`target/coopshield-soc-backend-bom.json`). Metas, gates
de segurança e exceções: [docs/devsecops.md](../docs/devsecops.md).

O build empacota o artefato executável em `app/target/coopshield-soc.jar`.

## Perfis

| Perfil | Uso |
|--------|-----|
| `local` | Execução local fora de container, logs em nível DEBUG para o pacote do projeto, MongoDB em `localhost:27017`, Kafka em `localhost:9092` |
| `docker` | Execução via Docker Compose, logs em nível INFO, MongoDB/Kafka via `SPRING_DATA_MONGODB_URI`/`SPRING_KAFKA_BOOTSTRAP_SERVERS` injetadas pelo Compose |

## Imagem Docker

```bash
docker build -t coopshield-soc-backend -f backend/Dockerfile backend
docker run -p 8080:8080 -e SPRING_PROFILES_ACTIVE=docker coopshield-soc-backend
```

A imagem usa build multi-stage (Maven + JDK 21 para build, JRE 21 para runtime), roda
com usuário não privilegiado e expõe um `HEALTHCHECK` sobre `/actuator/health/liveness`,
na porta de gerenciamento quando `MANAGEMENT_SERVER_PORT` está definida (perfil `docker`).

## Limitações conhecidas

Todas as fases do roadmap estão concluídas. O que segue são limites assumidos do MVP, não
trabalho pendente:

- Nenhuma ação de playbook é real: todo passo executado é registrado como simulado.
- A promoção a incidente grava `incidents` e depois `alerts`, sem transação
  multi-documento; as métricas do SOC varrem as duas coleções a cada chamada
  (adequado ao volume sintético do MVP) — ver ADR-017.
- O laboratório publica em lote, de forma síncrona; o acompanhamento visual etapa por
  etapa fica no Laboratório do frontend, que consulta os alertas pelo `correlationId`.
  A API não filtra alertas por `correlationId` nem expõe os eventos de uma execução, por
  isso o frontend filtra no cliente e, no modo ao vivo, mostra só a contagem de eventos.
- `riskScore` gravado em `detection_matches` continua sendo o `baseRiskScore`
  provisório da regra; a pontuação final explicável vive em `risk_assessments` (Fase 7),
  porque nenhum módulo escreve na coleção de outro — ver
  [ADR-015](../docs/adr/ADR-015-motor-de-risco.md).
- O histórico de reincidência do motor de risco também é em memória, de instância única
  (mesma limitação aceita do histórico de detecção).
- O histórico de agregação do motor de detecção é em memória, de uma única instância do
  backend — perdido a reinício do processo, não distribuído entre réplicas (aceitável
  para o MVP de instância única, ver ADR-014).
- As chaves padrão de `dataprotection` são públicas e servem só para a demonstração
  local; sem Vault/KMS, a rotação da chave de cifragem é manual (`previous-keys`) e a
  chave de token não deve ser trocada sem migração, pois quebra a correlação com eventos
  antigos. `networkContext.ipHash` continua SHA-256 sem chave (Fase 4) — ver
  [ADR-018](../docs/adr/ADR-018-protecao-de-dados-implementacao.md).
- Spring Framework 6.2 (via Spring Boot 3.5) tem dois CVEs críticos corrigidos só no
  Spring 7 (CVE-2026-47884, XsltView; CVE-2026-47890, SSE com view fragments). Nenhum dos
  dois recursos é usado; a exceção está em `.trivyignore` com validade até 2027-06-30,
  quando a migração para o Spring Boot 4 precisa estar decidida — ver
  [DevSecOps](../docs/devsecops.md).
- Sem política de arquivamento/expurgo formal para `audit_logs` além do TTL nativo já
  aplicado a `refresh_tokens` — retenção é indefinida no MVP (ver
  [Riscos Técnicos](../docs/architecture/technical-risks.md)).
