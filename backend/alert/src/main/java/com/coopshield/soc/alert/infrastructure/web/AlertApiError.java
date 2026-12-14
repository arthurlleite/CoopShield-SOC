package com.coopshield.soc.alert.infrastructure.web;

import java.util.List;

/** Corpo de erro generico da API de alertas (nunca carrega dado sensivel). */
public record AlertApiError(String error, String message, List<String> violations) {

    public static AlertApiError of(String error, String message) {
        return new AlertApiError(error, message, List.of());
    }
}
