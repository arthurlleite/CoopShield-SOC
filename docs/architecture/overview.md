# Arquitetura — CoopShield SOC

> **Aviso:** Projeto independente, educacional e de portfólio. Todos os dados, eventos e
> cenários referenciados nesta arquitetura são sintéticos.

## 1. Estilo Arquitetural

CoopShield SOC adota, no MVP, um **monólito modular orientado a eventos**, estruturado
internamente com **arquitetura hexagonal** (portas e adaptadores) e princípios de
**Domain-Driven Design (DDD)**. A justificativa completa está registrada em
[ADR-001](../adr/ADR-001-monolito-modular.md) e [ADR-009](../adr/ADR-009-arquitetura-hexagonal.md).

Motivações:

- Reduz a complexidade operacional do MVP (um único deploy, um único banco de dados,
  uma única pipeline) sem abrir mão de limites de domínio bem definidos.
- Cada módulo é internamente organizado em `domain` (regras de negócio, sem dependência
  de framework), `application` (casos de uso/portas) e `infrastructure` (adaptadores:
  REST, Kafka, MongoDB).
- Os módulos se comunicam por interfaces explícitas e por eventos internos/Kafka, nunca
  por acesso direto a repositórios de outro módulo — o que permite, no futuro, extrair
  um módulo para um microsserviço próprio sem reescrever sua lógica de domínio.

## 2. Diagrama de Contexto

```mermaid
flowchart LR
    subgraph Client["Cliente"]
        FE["Frontend React\n(Live Mode / Demo Mode)"]
    end

    subgraph Backend["Spring Boot Modular Monolith"]
        API["API REST"]
    end

    K["Apache Kafka"]
    DB[("MongoDB")]
    OBS["Prometheus / Grafana / OpenTelemetry"]
    GHP["GitHub Pages\n(Demo Mode estático)"]

    FE -- "HTTPS / REST (Live Mode)" --> API
    FE -. "JSON estático (Demo Mode)" .-> GHP
    API --> K
    K --> API
    API --> DB
    API -- "métricas / traces" --> OBS
```

## 3. Diagrama de Módulos (Monólito Modular)

```mermaid
flowchart TB
    subgraph Modulos["Spring Boot Modular Monolith"]
        IDT["identity"]
        ACC["accesscontrol"]
        ING["eventingestion"]
        NORM["eventnormalization"]
        DP["dataprotection"]
        DET["detection"]
        RISK["risk"]
        ALERT["alert"]
        INC["incident"]
        PB["playbook"]
        AUD["audit"]
        OBSV["observability"]
        SIM["simulation"]
        SK["sharedkernel"]
    end

    ING --> NORM
    NORM --> DP
    DP --> DET
    DET --> RISK
    RISK --> ALERT
    ALERT --> INC
    INC --> PB
    IDT --> ACC
    ACC --> ING
    ACC --> ALERT
    ACC --> INC
    IDT --> AUD
    ACC --> AUD
    DP --> AUD
    ALERT --> AUD
    INC --> AUD
    SIM --> ING
    SK -.-> IDT
    SK -.-> ACC
    SK -.-> ING
    SK -.-> NORM
    SK -.-> DP
    SK -.-> DET
    SK -.-> RISK
    SK -.-> ALERT
    SK -.-> INC
    SK -.-> PB
    SK -.-> AUD
    OBSV -.-> ING
    OBSV -.-> DET
    OBSV -.-> ALERT
```

`sharedkernel` fornece tipos e contratos comuns (ex.: `EventEnvelope`, `CorrelationId`,
`RiskFactor`) e não depende de nenhum outro módulo. `observability` observa os demais
módulos de forma transversal (métricas/tracing), sem participar do fluxo de negócio.

## 4. Fluxo Orientado a Eventos

```mermaid
sequenceDiagram
    participant SIM as Simulator
    participant ING as eventingestion
    participant NORM as eventnormalization
    participant DP as dataprotection
    participant DET as detection
    participant RISK as risk
    participant ALERT as alert
    participant INC as incident

    SIM->>ING: publica evento sintético (security.raw-events)
    ING->>NORM: valida e encaminha
    NORM->>DP: evento normalizado
    DP->>DP: identifica e tokeniza dados sensíveis
    DP->>DET: evento tokenizado (security.normalized-events)
    DET->>DET: avalia regras YAML
    DET->>RISK: regra(s) acionada(s) (security.detection-alerts)
    RISK->>RISK: calcula score explicável
    RISK->>ALERT: pontuação explicável (security.risk-scores)
    ALERT->>INC: promove para incidente (quando aplicável)
```

## 5. Módulos do Backend

| Módulo | Responsabilidade |
|--------|--------------------|
| `identity` | Autenticação, usuários, refresh tokens, política de senha e bloqueio |
| `accesscontrol` | Autorização por perfil (RBAC), verificação de permissões nos demais módulos |
| `eventingestion` | Recepção e validação inicial de eventos brutos (API/Kafka) — real desde a Fase 4 |
| `eventnormalization` | Normalização de eventos para o modelo comum — real desde a Fase 4 |
| `dataprotection` | Classificação, tokenização, mascaramento e controle de destokenização — real desde a Fase 9 ([ADR-018](../adr/ADR-018-protecao-de-dados-implementacao.md)) |
| `detection` | Carregamento de regras YAML e avaliação contra eventos normalizados — real desde a Fase 6 |
| `risk` | Cálculo de pontuação de risco explicável (severidade, tática MITRE, excedente de volume, reincidência do ator) — real desde a Fase 7 |
| `alert` | Alertas idempotentes a partir de `security.risk-scores`, prioridade P1–P4, máquina de estados auditada — real desde a Fase 8 |
| `incident` | Promoção de alertas a incidente, ciclo de vida NIST, evidências, linha do tempo, notas, execução simulada de playbooks, métricas do SOC (MTTD/MTTA/MTTR) e `security.incidents` — real desde a Fase 8 |
| `playbook` | Catálogo YAML de playbooks defensivos validado na inicialização, recomendação determinística e execução simulada de passos — real desde a Fase 8 |
| `audit` | Trilha de auditoria de ações sensíveis e privilegiadas |
| `observability` | Métricas, health checks, correlação de logs |
| `simulation` | Geração de personagens, cenários e eventos sintéticos — real desde a Fase 5 |
| `logaudit` | Auditoria automatizada de logs (firewall, DHCP, VPN/AD, NetFlow, inventário): 14 detectores, KRIs, matriz 5×5, plano de ação 5W2H, relatório HTML/MD/CSV/NDJSON ECS — ver [ADR-016](../adr/ADR-016-auditoria-automatizada-de-logs.md) |
| `sharedkernel` | Tipos, contratos e utilitários comuns entre módulos |

## 6. Limites de Domínio

- Nenhum módulo acessa a coleção MongoDB de outro módulo diretamente; todo acesso
  cruzado ocorre via interface de aplicação (porta) exposta pelo módulo dono do dado.
- `dataprotection` é a única fronteira autorizada a tokenizar/destokenizar; nenhum outro
  módulo implementa lógica própria de proteção de dados.
- `detection` e `risk` são desacoplados: `detection` decide *que* regra foi acionada,
  `risk` decide *quanto* de risco isso representa — permitindo evoluir o cálculo de
  risco (ex.: futura integração estatística/UEBA) sem alterar as regras.
- `audit` recebe eventos de auditoria dos demais módulos via uma porta comum
  (`AuditPort`), nunca lendo diretamente o estado interno de outro módulo.
- `simulation` depende apenas da porta pública de `eventingestion`; não tem acesso
  privilegiado a nenhum outro módulo.
- `incident` depende de `alert` e de `playbook` somente na infraestrutura, por meio de
  adaptadores para as portas `LinkedAlertsPort` e `PlaybookPort`; `alert` e `playbook`
  não conhecem `incident` (sem ciclo). Promover alertas e resolvê-los ao encerrar o
  incidente são chamadas ao serviço de aplicação de `alert`, nunca escrita direta na
  coleção `alerts` (ver [ADR-017](../adr/ADR-017-alertas-incidentes-playbooks.md)).

## 7. Modelo de Dados (visão conceitual)

O modelo de dados é construído incrementalmente: cada fase cria as coleções, índices e
estratégias de retenção do(s) módulo(s) de domínio que ela implementa, seguindo o
padrão de adaptador MongoDB estabelecido na Fase 3
([ADR-012](../adr/ADR-012-mongodb-real-fase-3.md)). Na Fase 3, as coleções `users`,
`refresh_tokens` (módulo `identity`) e `audit_logs` (módulo `audit`) já existem e são
reais; as demais aparecem no diagrama conceitual abaixo mas só passam a existir como
coleções MongoDB quando seus módulos donos forem implementados (ver tabela de fases em
ADR-012). Na Fase 8 surgem `alerts` e `incidents`; notas de investigação ficam na linha
do tempo do incidente e o catálogo de playbooks é YAML em memória, então as coleções
`investigation_notes` e `playbooks` não são criadas
([ADR-017](../adr/ADR-017-alertas-incidentes-playbooks.md)).

```mermaid
erDiagram
    USER ||--o{ SECURITY_EVENT : "actor em"
    SECURITY_EVENT ||--o{ ALERT : "evidencia"
    ALERT }o--|| DETECTION_RULE : "aciona"
    ALERT }o--o{ INCIDENT : "compõe"
    INCIDENT ||--o{ INVESTIGATION_NOTE : "possui"
    INCIDENT }o--|| PLAYBOOK : "utiliza"
    SECURITY_EVENT ||--o{ PROTECTED_DATA : "referencia"
    USER ||--o{ AUDIT_LOG : "gera"
    DEVICE ||--o{ SECURITY_EVENT : "origem de"
    USER ||--o{ USER_BASELINE : "possui"
```

Entidades principais (detalhamento completo na Fase 3): `User`, `Role`,
`SecurityEvent`, `Alert`, `Incident`, `InvestigationNote`, `DetectionRule`, `Playbook`,
`AuditLog`, `ProtectedData`, `UserBaseline`, `Device`, `RefreshToken`, `SimulationRun`.

## 8. Modo Demo vs. Modo Live

Ver [ADR-007](../adr/ADR-007-demo-live-mode.md) para a decisão completa. Resumo:

- **DEMO_MODE**: front-end estático publicado no GitHub Pages, consumindo arquivos JSON
  sintéticos versionados no repositório; não depende de backend, Kafka ou MongoDB; não
  contém segredos.
- **LIVE_MODE**: front-end consumindo a API Spring Boot real, com autenticação,
  ingestão via Kafka e persistência em MongoDB; usado na execução local via Docker
  Compose.

## Documentos Relacionados

- [Estrutura do Repositório](repository-structure.md)
- [Perfis e Permissões](roles-permissions.md)
- [Riscos Técnicos](technical-risks.md)
- [ADRs](../adr/)
- [Roadmap](../roadmap.md)
