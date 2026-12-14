package com.coopshield.soc.incident.application;

import java.util.UUID;

/** Incidente inexistente. Mapeada para HTTP 404. */
public class IncidentNotFoundException extends RuntimeException {

    public IncidentNotFoundException(UUID incidentId) {
        super("Unknown incident: " + incidentId);
    }
}
