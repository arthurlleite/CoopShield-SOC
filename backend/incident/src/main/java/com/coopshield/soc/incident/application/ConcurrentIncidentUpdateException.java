package com.coopshield.soc.incident.application;

/**
 * O incidente foi alterado por outra requisicao entre a leitura e a escrita.
 * Mapeada para HTTP 409.
 */
public class ConcurrentIncidentUpdateException extends RuntimeException {

    public ConcurrentIncidentUpdateException(String message, Throwable cause) {
        super(message, cause);
    }
}
