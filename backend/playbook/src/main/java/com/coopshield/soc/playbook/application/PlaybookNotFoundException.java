package com.coopshield.soc.playbook.application;

/**
 * Playbook (ou passo de playbook) inexistente no catalogo. A mensagem
 * carrega apenas o identificador solicitado - nunca dado sensivel.
 */
public class PlaybookNotFoundException extends RuntimeException {

    public PlaybookNotFoundException(String reference) {
        super("Unknown playbook or step: " + reference);
    }
}
