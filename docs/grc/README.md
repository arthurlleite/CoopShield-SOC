# Governança, Risco e Conformidade (GRC) — Risco Cibernético

> Material educacional. A organização, a rede, as pessoas e os incidentes descritos aqui
> são **fictícios**. Os documentos mostram *como* um programa de risco cibernético pode
> ser estruturado e medido; não descrevem nenhuma instituição real.

Esta pasta reúne a camada de **gestão de risco cibernético** do CoopShield SOC: o
que transforma alertas e logs técnicos em informação de risco para a gestão
(indicadores, matriz, plano de ação, auditoria periódica e conformidade).

## Por que esta camada existe

Em trabalhos, projetos e estágios, um padrão se repetiu: sistemas com falhas de
segurança conhecidas que ninguém media, auditorias feitas à mão em planilhas,
logs coletados mas nunca lidos e riscos discutidos sem número nenhum para sustentar a
conversa. O CoopShield SOC foi planejado para atacar exatamente isso. Logs viram
evidência, evidência vira achado, achado vira risco quantificado e risco vira plano de
ação com dono e prazo, de forma automática, repetível e rastreável.

## Documentos

| Documento | Para que serve |
|---|---|
| [Registro de riscos e cenários de incidente](risk-register.md) | Riscos cibernéticos identificados, análise (probabilidade × impacto), tratamento e cenários de incidente |
| [Catálogo de KRIs](kri-catalog.md) | Os 10 indicadores-chave de risco: fórmula, fonte, limites verde/âmbar/vermelho e controle relacionado |
| [Mapeamento ISO/IEC 27001, 27002 e 27032](iso-mapping.md) | Como cada detector e controle do projeto se relaciona com as normas |
| [Programa de auditoria periódica](audit-program.md) | Ciclo de auditoria contínua (diário, mensal, trimestral, anual), escopo, evidências e papéis |
| [Anatomia de um ataque](attack-anatomy.md) | O cenário de exemplo contado passo a passo pela Cyber Kill Chain e pelo MITRE ATT&CK |
| [Arquitetura de rede de referência](network-architecture.md) | LAN, WAN, VLANs, DMZ, VPN, fluxos TCP/IP permitidos e onde cada log é gerado |
| [Contexto regulatório](regulatory-context.md) | Resolução CMN nº 4.893/2021, LGPD e como o projeto gera evidências para elas |

## Ligação com o código

| Conceito de GRC | Onde está implementado |
|---|---|
| Identificação e análise de riscos a partir de logs | `backend/logaudit` (14 detectores, [ADR-016](../adr/ADR-016-auditoria-automatizada-de-logs.md)) |
| Matriz probabilidade × impacto (5×5) | `LogAuditAnalyzer` / `RiskLevel` |
| Indicadores-chave de risco (KRIs) | `KriCalculator` |
| Plano de ação e mitigação (5W2H com SLA) | `ActionPlanBuilder` |
| Auditoria periódica automatizada | `ScheduledLogAuditJob` (inbox → relatório → arquivo) |
| Trilha de auditoria da própria plataforma | `backend/audit` (`LOG_AUDIT_REPORT_GENERATED`) |
| Score de risco por alerta | `backend/risk` ([ADR-015](../adr/ADR-015-motor-de-risco.md)) |
| Relatório pronto (HTML, Markdown, JSON, CSV, NDJSON/ECS) | [`samples/log-audit/report`](../../samples/log-audit/report/) |

## Ciclo de gestão de risco adotado

```mermaid
flowchart LR
    A[Contexto e escopo] --> B[Identificação<br/>detectores sobre logs]
    B --> C[Análise<br/>probabilidade × impacto]
    C --> D[Avaliação<br/>nível e apetite]
    D --> E[Tratamento<br/>plano 5W2H]
    E --> F[Monitoramento<br/>KRIs e auditoria periódica]
    F --> B
    F --> G[Comunicação<br/>relatório executivo]
```

O ciclo segue a lógica da ISO/IEC 27005 e da ISO 31000 (contexto → identificação →
análise → avaliação → tratamento → monitoramento e comunicação), aplicada de forma
automatizada sobre dados sintéticos.
