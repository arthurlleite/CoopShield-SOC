package com.coopshield.soc.incident.domain;

/** Operacao incompativel com o estado atual do incidente. Mapeada para HTTP 409. */
public class IllegalIncidentTransitionException extends RuntimeException {

    public IllegalIncidentTransitionException(String message) {
        super(message);
    }

    public static IllegalIncidentTransitionException of(IncidentStatus from, IncidentStatus to) {
        return new IllegalIncidentTransitionException("Transition " + from + " -> " + to + " is not allowed");
    }
}
