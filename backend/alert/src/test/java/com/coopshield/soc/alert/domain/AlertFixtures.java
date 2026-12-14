package com.coopshield.soc.alert.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Fabricas de dados sinteticos para os testes do modulo alert. */
public final class AlertFixtures {

    public static final Instant DETECTED_AT = Instant.parse("2026-08-24T10:00:00Z");
    public static final Instant CREATED_AT = Instant.parse("2026-08-24T10:00:05Z");

    private AlertFixtures() {
    }

    public static AlertCandidate candidate(UUID matchId, int score, AlertSeverity severity) {
        return new AlertCandidate(UUID.randomUUID(), matchId, "RULE-001", "Falhas seguidas de sucesso",
                "synthetic-user-01", UUID.randomUUID().toString(), severity, "Credential Access",
                "T1110 - Brute Force", "playbook-conta-possivelmente-comprometida", score,
                List.of(new AlertRiskFactor("SEVERITY", 45, "Severidade HIGH (+45)")),
                List.of(UUID.randomUUID().toString()), DETECTED_AT);
    }

    public static AlertCandidate candidate() {
        return candidate(UUID.randomUUID(), 82, AlertSeverity.HIGH);
    }

    public static Alert newAlert() {
        return Alert.create(candidate(), UUID.randomUUID(), CREATED_AT);
    }

    /** Leva um alerta NEW ate o estado pedido por um caminho valido da maquina de estados. */
    public static Alert alertIn(AlertStatus status) {
        Alert alert = newAlert();
        Instant at = CREATED_AT.plusSeconds(60);
        return switch (status) {
            case NEW -> alert;
            case ACKNOWLEDGED -> alert.transitionTo(AlertStatus.ACKNOWLEDGED, "analyst", null, at);
            case IN_TRIAGE -> alertIn(AlertStatus.ACKNOWLEDGED).transitionTo(AlertStatus.IN_TRIAGE, "analyst", null, at);
            case ESCALATED -> alertIn(AlertStatus.ACKNOWLEDGED).escalate(UUID.randomUUID(), "analyst", at);
            case RESOLVED -> alertIn(AlertStatus.IN_TRIAGE).transitionTo(AlertStatus.RESOLVED, "analyst", "ok", at);
            case FALSE_POSITIVE -> alertIn(AlertStatus.ACKNOWLEDGED)
                    .transitionTo(AlertStatus.FALSE_POSITIVE, "analyst", "benigno", at);
        };
    }
}
