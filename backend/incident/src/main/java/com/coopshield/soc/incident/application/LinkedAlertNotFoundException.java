package com.coopshield.soc.incident.application;

import java.util.UUID;

/** Alerta informado para promocao inexistente. Mapeada para HTTP 404. */
public class LinkedAlertNotFoundException extends RuntimeException {

    public LinkedAlertNotFoundException(UUID alertId) {
        super("Unknown alert: " + alertId);
    }
}
