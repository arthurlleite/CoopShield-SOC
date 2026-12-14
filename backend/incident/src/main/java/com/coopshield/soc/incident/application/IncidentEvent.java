package com.coopshield.soc.incident.application;

import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Evento de ciclo de vida de um incidente, com o estado do incidente apos a
 * acao. {@code previousStatus} so e preenchido em mudancas de status.
 */
public record IncidentEvent(UUID eventId, IncidentEventType type, Incident incident, IncidentStatus previousStatus,
                            String actor, Instant occurredAt) {

    public IncidentEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(incident, "incident must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
