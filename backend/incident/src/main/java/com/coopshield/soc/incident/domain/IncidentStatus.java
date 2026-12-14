package com.coopshield.soc.incident.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Ciclo de vida do incidente, alinhado as fases do NIST SP 800-61 (ver
 * docs/adr/ADR-017-alertas-incidentes-playbooks.md):
 *
 * <pre>
 * OPEN          -&gt; INVESTIGATING
 * INVESTIGATING -&gt; CONTAINED | CLOSED   (CLOSED direto apenas para falso positivo/benigno)
 * CONTAINED     -&gt; ERADICATED
 * ERADICATED    -&gt; RECOVERED
 * RECOVERED     -&gt; CLOSED               (apenas verdadeiro positivo)
 * CLOSED        -&gt; (terminal)
 * </pre>
 *
 * CLOSED e terminal: nova atividade relacionada gera um novo incidente,
 * preservando a integridade das metricas (MTTR) e da trilha de auditoria.
 */
public enum IncidentStatus {
    OPEN,
    INVESTIGATING,
    CONTAINED,
    ERADICATED,
    RECOVERED,
    CLOSED;

    private static final Map<IncidentStatus, Set<IncidentStatus>> ALLOWED = Map.of(
            OPEN, EnumSet.of(INVESTIGATING),
            INVESTIGATING, EnumSet.of(CONTAINED, CLOSED),
            CONTAINED, EnumSet.of(ERADICATED),
            ERADICATED, EnumSet.of(RECOVERED),
            RECOVERED, EnumSet.of(CLOSED),
            CLOSED, EnumSet.noneOf(IncidentStatus.class));

    public boolean canTransitionTo(IncidentStatus target) {
        return ALLOWED.get(this).contains(target);
    }

    public Set<IncidentStatus> allowedTargets() {
        Set<IncidentStatus> targets = ALLOWED.get(this);
        return targets.isEmpty() ? EnumSet.noneOf(IncidentStatus.class) : EnumSet.copyOf(targets);
    }

    /** Incidente ainda em tratamento (entra em "incidentes abertos"). */
    public boolean open() {
        return this != CLOSED;
    }

    /** Estados em que acoes de resposta (passos de playbook) podem ser executadas. */
    public boolean acceptsResponseActions() {
        return this == INVESTIGATING || this == CONTAINED || this == ERADICATED || this == RECOVERED;
    }
}
