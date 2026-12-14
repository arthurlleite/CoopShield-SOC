package com.coopshield.soc.alert.domain;

/**
 * Comando sobre um alerta com dado de entrada invalido (ex.: justificativa
 * ausente quando obrigatoria). Mapeada para HTTP 400.
 */
public class InvalidAlertCommandException extends RuntimeException {

    public InvalidAlertCommandException(String message) {
        super(message);
    }
}
