package com.coopshield.soc.incident.domain;

import java.util.Collection;

/**
 * Severidade do incidente: a maior severidade entre os alertas promovidos.
 * A ordem das constantes e significativa (LOW &lt; MEDIUM &lt; HIGH &lt; CRITICAL).
 */
public enum IncidentSeverity {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public static IncidentSeverity max(Collection<IncidentSeverity> severities) {
        return severities.stream().max(Enum::compareTo)
                .orElseThrow(() -> new IllegalArgumentException("at least one severity is required"));
    }
}
