package com.coopshield.soc.incident.domain;

/** Comando com dado de entrada invalido para a regra de negocio. Mapeada para HTTP 400. */
public class InvalidIncidentCommandException extends RuntimeException {

    public InvalidIncidentCommandException(String message) {
        super(message);
    }
}
