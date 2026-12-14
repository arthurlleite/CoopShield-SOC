package com.coopshield.soc.incident.infrastructure.kafka;

import com.coopshield.soc.incident.application.IncidentEvent;
import com.coopshield.soc.incident.domain.Incident;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Forma de serializacao (JSON) de um evento de ciclo de vida publicado em
 * {@code security.incidents}, com chave {@code incidentId} (ordem garantida
 * por incidente). Carrega apenas identificadores e estados: o texto de
 * notas, motivos e resumos de encerramento nunca sai do documento do
 * incidente (RNF-02).
 */
public record IncidentLifecycleMessage(
        String eventId,
        String eventType,
        String incidentId,
        String title,
        String severity,
        String status,
        String previousStatus,
        String classification,
        List<String> alertIds,
        List<String> ruleIds,
        List<String> correlationIds,
        String recommendedPlaybookId,
        String assignee,
        String actor,
        Instant occurredAt
) {

    public static IncidentLifecycleMessage from(IncidentEvent event) {
        Incident incident = event.incident();
        return new IncidentLifecycleMessage(event.eventId().toString(), event.type().name(),
                incident.incidentId().toString(), incident.title(), incident.severity().name(),
                incident.status().name(), event.previousStatus() == null ? null : event.previousStatus().name(),
                incident.classification() == null ? null : incident.classification().name(),
                incident.alertIds().stream().map(UUID::toString).toList(), incident.ruleIds(),
                incident.correlationIds(), incident.recommendedPlaybookId(), incident.assignee(), event.actor(),
                event.occurredAt());
    }
}
