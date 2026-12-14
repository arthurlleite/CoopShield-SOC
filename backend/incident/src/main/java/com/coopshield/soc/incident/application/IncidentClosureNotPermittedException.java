package com.coopshield.soc.incident.application;

import java.util.UUID;

/** Encerramento de incidente CRITICAL sem perfil SOC_MANAGER. Mapeada para HTTP 403. */
public class IncidentClosureNotPermittedException extends RuntimeException {

    public IncidentClosureNotPermittedException(UUID incidentId) {
        super("Closing critical incident " + incidentId + " requires SOC_MANAGER");
    }
}
