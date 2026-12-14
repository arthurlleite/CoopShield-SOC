# ADR-019: Observabilidade — Métricas do Pipeline, Probes, Correlação e Traces

- **Status:** Aceito
- **Data:** 2026-12-14

## Contexto

A Fase 11 entrega a observabilidade prevista em RNF-04 ("métricas, health checks, logs
estruturados com correlation ID") e no critério da fase: "métricas expostas e coletadas
por Prometheus; dashboards Grafana provisionados; health/readiness/liveness funcionando".
A visão de arquitetura ([overview](../architecture/overview.md)) já define o módulo
`observability` como transversal: ele observa os demais módulos, mas não participa do
fluxo de negócio.

Três restrições moldaram as decisões:

1. **Não acoplar os módulos de negócio a métricas.** Instrumentar `detection`, `risk`,
   `alert` e `incident` com contadores Micrometer espalharia uma dependência técnica por
   todo o domínio e exigiria mexer em cada módulo a cada métrica nova.
2. **Métrica não pode vazar dado sensível (RNF-02).** Um rótulo com `actorUserId`, IP ou
   CPF ficaria gravado no Prometheus por toda a retenção, fora de qualquer controle de
   destokenização — e explodiria a cardinalidade das séries.
3. **O endpoint de métricas não pode ficar aberto na porta pública da API**, mas o
   Prometheus não tem como obter um JWT para coletar.

## Decisão

### Métricas do pipeline lidas dos tópicos Kafka

O módulo `observability` assina, com um consumer group próprio (`observability`), os seis
tópicos de segurança (`security.raw-events`, `security.normalized-events`,
`security.dead-letter`, `security.detection-alerts`, `security.risk-scores`,
`security.incidents`). Cada mensagem vira contagem na etapa correspondente
(`PipelineStage`); nenhum módulo de negócio sabe que está sendo medido. Por ser um grupo
separado, a observação não disputa partições com os consumidores reais nem altera seus
offsets. O grupo começa do offset mais recente (`latest`): métricas descrevem o que
acontece a partir de agora, sem reprocessar o histórico a cada reinício.

| Métrica (Prometheus) | Rótulos | Significado |
|---|---|---|
| `coopshield_pipeline_messages_total` | `stage` | Mensagens por etapa (visão geral) |
| `coopshield_pipeline_ingested_total` | `source`, `event_type` | Eventos brutos recebidos |
| `coopshield_pipeline_normalized_total` | `event_type`, `data_classification` | Eventos validados e normalizados |
| `coopshield_pipeline_dead_lettered_total` | — | Eventos rejeitados na normalização |
| `coopshield_pipeline_detected_total` | `rule_id`, `severity`, `mitre_tactic` | Correspondências de regra |
| `coopshield_pipeline_risk_scored_total` | `rule_id`, `severity` | Pontuações de risco calculadas |
| `coopshield_pipeline_incident_event_total` | `event_type`, `status`, `severity` | Eventos de ciclo de vida de incidente |
| `coopshield_risk_score` (summary + SLO 25/50/70/85/100) | `severity` | Distribuição das pontuações 0–100 |
| `coopshield_pipeline_last_message_seconds` | `stage` | Instante da última mensagem (detecta pipeline parado) |

### Rótulos por lista de permissão, com sanitização

Cada etapa declara os únicos campos que podem virar rótulo. Os valores passam por
`MetricLabels.sanitize`: minúsculas, no máximo 64 caracteres, apenas `[a-z0-9._-]` e com
pelo menos uma letra — um valor só de dígitos e pontuação pode ser CPF, telefone ou IP.
Qualquer coisa fora disso vira `unknown`. Mensagens que não são JSON (típicas da
dead-letter) são contadas sem rótulos e seu conteúdo nunca vai para o log. Os testes
cobrem os dois casos.

### Probes e health checks

`/actuator/health/liveness` depende só do estado interno da aplicação;
`/actuator/health/readiness` inclui `mongo` e um health check de Kafka próprio
(`KafkaClusterHealthIndicator`, o Spring Boot não traz um), com timeout de 3 s. Sem banco
ou broker a instância sai do balanceamento, mas não é reiniciada à toa enquanto a
dependência volta. Os detalhes continuam ocultos (`show-details: never`).

### Correlação de logs e traces

- `CorrelationIdFilter` garante um `X-Correlation-Id` em toda requisição: reaproveita o
  cabeçalho recebido quando é um UUID válido, senão gera um novo; grava no MDC e devolve
  na resposta, inclusive em 401/403 (o filtro roda antes do Spring Security). Um
  cabeçalho fora do formato é descartado, nunca copiado — impede injeção de linhas falsas
  no log.
- Micrometer Tracing com a ponte OpenTelemetry gera `traceId`/`spanId`, propagados nos
  cabeçalhos das mensagens Kafka (`observation-enabled` em template e listener): um trace
  atravessa ingestão, normalização, detecção, risco e alerta. O exportador OTLP só é
  criado quando `MANAGEMENT_OTLP_TRACING_ENDPOINT` é definido; o docker-compose aponta para
  o Jaeger.
- Toda linha de log traz `[traceId,spanId,correlationId]`. No perfil `docker` os logs saem
  estruturados em ECS (Elastic Common Schema), com esses campos do MDC, prontos para um
  coletor.

### Porta de gerenciamento interna

No perfil `docker`, `MANAGEMENT_SERVER_PORT=9091` move todo o `/actuator` para uma porta
que não é publicada no host: só o Prometheus, dentro da rede do compose, a alcança. Por
isso `/actuator/prometheus` pode ser liberado sem autenticação na cadeia de segurança — na
porta pública (8080) ele não existe. Fora do perfil `docker` o endpoint nem é exposto.

### Pilha local

`docker compose up` sobe também Prometheus 3 (coleta a cada 15 s, regras de alerta
provisionadas), Grafana 13 (datasource e o painel "CoopShield SOC — Operação"
provisionados por arquivo, somente leitura) e Jaeger 2 (UI de traces, OTLP só na rede
interna). Credenciais do Grafana vêm do `.env` (valores sintéticos de uso local, como as
do MongoDB).

As regras de alerta cobrem backend fora do ar, taxa de 5xx acima de 5%, p95 acima de 1 s,
eventos na dead-letter, pipeline parado (ingestão sem normalização há mais de 5 min) e
pico de detecções críticas.

## Alternativas Consideradas

- **Contadores Micrometer dentro de cada módulo de negócio** — mais preciso para medir
  latência interna, mas acopla o domínio a uma biblioteca técnica e cria conflito em cada
  módulo a cada métrica nova. Rejeitado pela restrição 1. A latência HTTP continua medida
  pelo próprio Spring (`http.server.requests`), e a de mensageria pelas observações do
  Spring Kafka.
- **Proteger `/actuator/prometheus` com autenticação básica** — exigiria um segundo
  mecanismo de credencial fora do JWT e um segredo a mais no Prometheus. A porta interna
  resolve o mesmo risco sem credencial nova.
- **Alertmanager** — envio de notificações (e-mail, chat) foge do escopo de um laboratório
  local. As regras ficam visíveis no Prometheus e no Grafana; plugar um Alertmanager é
  adição de configuração, sem mudança de código.

## Consequências

- Os testes unitários do módulo verificam rótulos, contagem, distribuição de risco,
  correlation ID (inclusive tentativa de injeção) e o health check do Kafka; o teste de
  integração `ObservabilityEndpointsIntegrationTest` (Testcontainers, executado no CI)
  verifica probes, cabeçalho de correlação, exposição Prometheus e a contagem de uma
  detecção publicada no Kafka, sem o ator aparecer nas métricas.
- Uma métrica nova do pipeline é só um campo novo na lista da etapa, sem tocar nos
  módulos de negócio.
- Com amostragem de traces em 100% (padrão do laboratório), o custo cresce com o volume;
  `TRACING_SAMPLING_PROBABILITY` reduz a taxa.
