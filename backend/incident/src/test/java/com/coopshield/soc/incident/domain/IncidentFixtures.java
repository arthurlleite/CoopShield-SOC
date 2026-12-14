package com.coopshield.soc.incident.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Fabricas de dados sinteticos para os testes do modulo incident. */
public final class IncidentFixtures {

    public static final Instant T0 = Instant.parse("2026-08-24T10:00:00Z");

    private IncidentFixtures() {
    }

    public static AlertSnapshot snapshot(String ruleId, IncidentSeverity severity, int score,
                                         LinkedAlertStatus status) {
        return new AlertSnapshot(UUID.randomUUID(), ruleId, "Regra " + ruleId, "synthetic-user-01",
                "corr-" + ruleId, severity, status, score, List.of("evt-" + ruleId),
                "playbook-conta-possivelmente-comprometida", T0, T0.plusSeconds(5), null, null);
    }

    public static AlertSnapshot snapshot(String ruleId, IncidentSeverity severity) {
        return snapshot(ruleId, severity, 60, LinkedAlertStatus.ACKNOWLEDGED);
    }

    public static Incident openIncident(IncidentSeverity severity) {
        return Incident.open(UUID.randomUUID(), null, List.of(snapshot("RULE-001", severity)),
                "playbook-conta-possivelmente-comprometida", null, "ana", T0.plusSeconds(60));
    }

    public static PlaybookExecution execution(String playbookId, String stepId) {
        return new PlaybookExecution(UUID.randomUUID(), playbookId, stepId, "Passo " + stepId, "CONTAINMENT",
                "BLOCK_ACCOUNT", true, true, "[SIMULADO] efeito", "ana", T0.plusSeconds(120));
    }

    /** Leva um incidente OPEN ate o estado pedido por um caminho valido. */
    public static Incident incidentIn(IncidentStatus status) {
        Incident incident = openIncident(IncidentSeverity.HIGH);
        Instant at = T0.plusSeconds(300);
        IncidentStatus[] path = {IncidentStatus.INVESTIGATING, IncidentStatus.CONTAINED, IncidentStatus.ERADICATED,
                IncidentStatus.RECOVERED, IncidentStatus.CLOSED};
        for (IncidentStatus step : path) {
            if (incident.status() == status) {
                return incident;
            }
            incident = step == IncidentStatus.CLOSED
                    ? incident.transitionTo(step, "ana", null, IncidentClassification.TRUE_POSITIVE, "Resolvido", at)
                    : incident.transitionTo(step, "ana", null, null, null, at);
        }
        return incident;
    }
}
