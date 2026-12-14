package com.coopshield.soc.logaudit.application;

/**
 * Pedido de auditoria invalido (sem fontes, fontes vazias ou acima do limite).
 */
public class InvalidLogAuditRequestException extends RuntimeException {

    public InvalidLogAuditRequestException(String message) {
        super(message);
    }
}
