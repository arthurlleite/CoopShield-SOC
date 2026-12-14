package com.coopshield.soc.alert.application;

import java.util.UUID;

/** Alerta inexistente. Mapeada para HTTP 404 (mensagem sem dado sensivel). */
public class AlertNotFoundException extends RuntimeException {

    private final UUID alertId;

    public AlertNotFoundException(UUID alertId) {
        super("Unknown alert: " + alertId);
        this.alertId = alertId;
    }

    public UUID alertId() {
        return alertId;
    }
}
