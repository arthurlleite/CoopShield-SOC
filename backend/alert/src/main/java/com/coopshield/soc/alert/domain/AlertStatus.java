package com.coopshield.soc.alert.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Estados do ciclo de vida de um alerta e a maquina de estados explicita
 * (ver docs/adr/ADR-017-alertas-incidentes-playbooks.md):
 *
 * <pre>
 * NEW            -&gt; ACKNOWLEDGED
 * ACKNOWLEDGED   -&gt; IN_TRIAGE | ESCALATED | FALSE_POSITIVE
 * IN_TRIAGE      -&gt; ESCALATED | RESOLVED | FALSE_POSITIVE
 * ESCALATED      -&gt; RESOLVED            (somente pelo encerramento do incidente)
 * RESOLVED       -&gt; IN_TRIAGE           (reabertura, com justificativa)
 * FALSE_POSITIVE -&gt; IN_TRIAGE           (reabertura, com justificativa)
 * </pre>
 *
 * Todo alerta precisa ser reconhecido antes de qualquer decisao, o que torna
 * o MTTA mensuravel. ESCALATED so e alcancado pela promocao a incidente e so
 * e deixado pelo encerramento desse incidente - nunca por transicao manual.
 */
public enum AlertStatus {
    NEW,
    ACKNOWLEDGED,
    IN_TRIAGE,
    ESCALATED,
    RESOLVED,
    FALSE_POSITIVE;

    private static final Map<AlertStatus, Set<AlertStatus>> ALLOWED = Map.of(
            NEW, EnumSet.of(ACKNOWLEDGED),
            ACKNOWLEDGED, EnumSet.of(IN_TRIAGE, ESCALATED, FALSE_POSITIVE),
            IN_TRIAGE, EnumSet.of(ESCALATED, RESOLVED, FALSE_POSITIVE),
            ESCALATED, EnumSet.of(RESOLVED),
            RESOLVED, EnumSet.of(IN_TRIAGE),
            FALSE_POSITIVE, EnumSet.of(IN_TRIAGE));

    public boolean canTransitionTo(AlertStatus target) {
        return ALLOWED.get(this).contains(target);
    }

    /**
     * Transicoes permitidas pela API de transicao manual: todas as do
     * diagrama, exceto entrar ou sair de ESCALATED (que pertencem ao fluxo
     * de incidente).
     */
    public boolean canTransitionManuallyTo(AlertStatus target) {
        return this != ESCALATED && target != ESCALATED && canTransitionTo(target);
    }

    public Set<AlertStatus> manualTargets() {
        Set<AlertStatus> targets = EnumSet.noneOf(AlertStatus.class);
        for (AlertStatus target : values()) {
            if (canTransitionManuallyTo(target)) {
                targets.add(target);
            }
        }
        return targets;
    }

    /** Alerta ainda aguardando decisao do SOC (entra na contagem de "alertas ativos"). */
    public boolean active() {
        return this == NEW || this == ACKNOWLEDGED || this == IN_TRIAGE;
    }

    /** Estados finais de decisao (o alerta nao exige mais acao do analista). */
    public boolean closed() {
        return this == RESOLVED || this == FALSE_POSITIVE;
    }

    /**
     * Encerrar (RESOLVED/FALSE_POSITIVE) ou reabrir um alerta exige
     * justificativa textual registrada no historico.
     */
    public boolean requiresReasonToReach(AlertStatus target) {
        return target.closed() || (closed() && target == IN_TRIAGE);
    }
}
