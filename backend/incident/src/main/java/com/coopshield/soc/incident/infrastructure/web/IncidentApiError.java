package com.coopshield.soc.incident.infrastructure.web;

import java.util.List;

/** Corpo de erro generico da API de incidentes (nunca carrega dado sensivel). */
public record IncidentApiError(String error, String message, List<String> violations) {

    public static IncidentApiError of(String error, String message) {
        return new IncidentApiError(error, message, List.of());
    }
}
