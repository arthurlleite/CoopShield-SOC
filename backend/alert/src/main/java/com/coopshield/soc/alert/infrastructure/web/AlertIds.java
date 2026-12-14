package com.coopshield.soc.alert.infrastructure.web;

import com.coopshield.soc.alert.application.AlertNotFoundException;

import java.util.UUID;

/**
 * Um identificador mal formado e tratado como inexistente (404), nunca como
 * erro interno - mesmo padrao de {@code RiskController}.
 */
final class AlertIds {

    private static final UUID MALFORMED = new UUID(0L, 0L);

    private AlertIds() {
    }

    static UUID parse(String alertId) {
        try {
            return UUID.fromString(alertId);
        } catch (IllegalArgumentException malformed) {
            throw new AlertNotFoundException(MALFORMED);
        }
    }
}
