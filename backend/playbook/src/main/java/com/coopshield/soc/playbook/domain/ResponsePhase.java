package com.coopshield.soc.playbook.domain;

/**
 * Fases do ciclo de resposta a incidentes do NIST SP 800-61 (rev. 2),
 * na ordem em que acontecem. Os passos de um playbook precisam respeitar
 * essa ordem (validado em {@link Playbook}).
 */
public enum ResponsePhase {
    PREPARATION,
    DETECTION_AND_ANALYSIS,
    CONTAINMENT,
    ERADICATION,
    RECOVERY,
    POST_INCIDENT
}
