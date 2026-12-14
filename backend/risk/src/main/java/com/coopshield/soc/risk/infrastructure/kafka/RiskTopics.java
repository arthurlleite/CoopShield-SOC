package com.coopshield.soc.risk.infrastructure.kafka;

/**
 * Nomes dos topicos Kafka relevantes para {@code risk}, conforme
 * docs/event-catalog/events.md. {@code DETECTION_ALERTS} e duplicado (nao
 * compartilhado via dependencia de modulo) do equivalente em
 * {@code detection} deliberadamente - ver
 * docs/adr/ADR-013-pipeline-ingestao-normalizacao.md.
 */
public final class RiskTopics {

    public static final String DETECTION_ALERTS = "security.detection-alerts";
    public static final String RISK_SCORES = "security.risk-scores";

    private RiskTopics() {
    }
}
