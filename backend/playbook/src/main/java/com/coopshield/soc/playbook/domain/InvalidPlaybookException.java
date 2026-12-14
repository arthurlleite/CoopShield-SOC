package com.coopshield.soc.playbook.domain;

/**
 * Lancada na inicializacao quando um arquivo YAML em {@code playbooks/} nao
 * atende ao schema esperado ou viola uma invariante de {@link Playbook} -
 * mesmo comportamento de falha rapida de {@code InvalidDetectionRuleException}.
 */
public class InvalidPlaybookException extends RuntimeException {

    public InvalidPlaybookException(String resourceName, String reason) {
        super("Invalid playbook in " + resourceName + ": " + reason);
    }
}
