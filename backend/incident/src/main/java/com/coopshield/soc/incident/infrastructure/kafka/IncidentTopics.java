package com.coopshield.soc.incident.infrastructure.kafka;

/** Topicos Kafka produzidos por {@code incident}, conforme docs/event-catalog/events.md. */
public final class IncidentTopics {

    public static final String INCIDENTS = "security.incidents";

    private IncidentTopics() {
    }
}
