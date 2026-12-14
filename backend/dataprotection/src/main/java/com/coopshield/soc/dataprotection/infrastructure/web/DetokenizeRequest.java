package com.coopshield.soc.dataprotection.infrastructure.web;

/**
 * Corpo de {@code POST /api/v1/data-protection/detokenize}. O ator vem do
 * token de acesso, nunca do corpo.
 */
public record DetokenizeRequest(String token, String justification, String correlationId) {

    @Override
    public String toString() {
        return "DetokenizeRequest[redacted]";
    }
}
