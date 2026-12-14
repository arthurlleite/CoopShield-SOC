package com.coopshield.soc.observability.domain;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Etapas do pipeline de seguranca observadas pelo modulo, cada uma ligada ao
 * topico Kafka que a materializa (docs/event-catalog/events.md). Para cada
 * etapa so os campos de {@link #labelFields()} viram rotulos de metrica:
 * nunca identificadores de pessoa, IP, dispositivo ou evento, que seriam
 * dado sensivel e explodiriam a cardinalidade das series no Prometheus.
 */
public enum PipelineStage {

    INGESTED("security.raw-events", "ingested", List.of("source", "eventType")),
    NORMALIZED("security.normalized-events", "normalized", List.of("eventType", "dataClassification")),
    DEAD_LETTERED("security.dead-letter", "dead_lettered", List.of()),
    DETECTED("security.detection-alerts", "detected", List.of("ruleId", "severity", "mitreTactic")),
    RISK_SCORED("security.risk-scores", "risk_scored", List.of("ruleId", "severity")),
    INCIDENT_EVENT("security.incidents", "incident_event", List.of("eventType", "status", "severity"));

    private final String topic;
    private final String label;
    private final List<String> labelFields;

    PipelineStage(String topic, String label, List<String> labelFields) {
        this.topic = topic;
        this.label = label;
        this.labelFields = labelFields;
    }

    public String topic() {
        return topic;
    }

    /** Valor do rotulo {@code stage} nas metricas. */
    public String label() {
        return label;
    }

    /** Campos da mensagem permitidos como rotulo, na ordem em que aparecem. */
    public List<String> labelFields() {
        return labelFields;
    }

    public static Optional<PipelineStage> fromTopic(String topic) {
        return Arrays.stream(values()).filter(stage -> stage.topic.equals(topic)).findFirst();
    }
}
