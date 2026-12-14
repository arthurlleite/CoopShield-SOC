package com.coopshield.soc.alert.domain;

/**
 * Operacao incompativel com o estado atual do alerta (transicao fora da
 * maquina de estados de {@link AlertStatus}, atribuicao de alerta ja
 * decidido etc.). Mapeada para HTTP 409.
 */
public class IllegalAlertTransitionException extends RuntimeException {

    public IllegalAlertTransitionException(String message) {
        super(message);
    }

    public static IllegalAlertTransitionException of(AlertStatus from, AlertStatus to) {
        return new IllegalAlertTransitionException("Transition " + from + " -> " + to + " is not allowed");
    }
}
