package com.coopshield.soc.incident.application;

/** Playbook ou passo inexistente no catalogo. Mapeada para HTTP 404. */
public class UnknownPlaybookStepException extends RuntimeException {

    public UnknownPlaybookStepException(String reference) {
        super("Unknown playbook or step: " + reference);
    }
}
