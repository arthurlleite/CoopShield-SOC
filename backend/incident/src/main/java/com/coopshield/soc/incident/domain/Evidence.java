package com.coopshield.soc.incident.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Evidencia vinculada ao incidente, sempre por referencia (nunca o dado bruto). */
public record Evidence(UUID evidenceId, EvidenceType type, String reference, String description, String addedBy,
                       Instant addedAt) {

    public Evidence {
        Objects.requireNonNull(evidenceId, "evidenceId must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(reference, "reference must not be null");
        Objects.requireNonNull(description, "description must not be null");
        Objects.requireNonNull(addedBy, "addedBy must not be null");
        Objects.requireNonNull(addedAt, "addedAt must not be null");
    }
}
