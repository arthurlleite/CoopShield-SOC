package com.coopshield.soc.alert.infrastructure.kafka;

/**
 * Topicos Kafka relevantes para {@code alert}. {@code RISK_SCORES} e
 * duplicado deliberadamente do equivalente em {@code risk} - ver
 * docs/adr/ADR-013-pipeline-ingestao-normalizacao.md.
 */
public final class AlertTopics {

    public static final String RISK_SCORES = "security.risk-scores";

    private AlertTopics() {
    }
}
