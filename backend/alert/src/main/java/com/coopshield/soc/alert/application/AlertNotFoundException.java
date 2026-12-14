package com.coopshield.soc.alert.application;

import java.util.UUID;

/** Alerta inexistente. Mapeada para HTTP 404 (mensagem sem dado sensivel). */
public class AlertNotFoundException extends RuntimeException {

    public AlertNotFoundException(UUID alertId) {
        super("Unknown alert: " + alertId);
    }
}
