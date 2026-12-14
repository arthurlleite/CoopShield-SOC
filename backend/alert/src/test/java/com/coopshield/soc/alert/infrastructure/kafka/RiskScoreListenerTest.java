package com.coopshield.soc.alert.infrastructure.kafka;

import com.coopshield.soc.alert.domain.AlertCandidate;
import com.coopshield.soc.alert.domain.AlertSeverity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RiskScoreListenerTest {

    private static final Instant DETECTED = Instant.parse("2026-08-24T10:00:00Z");
    private static final Instant COMPUTED = Instant.parse("2026-08-24T10:00:01Z");

    @Test
    void mapsAFullMessage() {
        RiskAssessmentMessage message = new RiskAssessmentMessage(UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), "RULE-010", "Exposicao", "synthetic-user-01", "corr-1", "CRITICAL",
                "Credential Access", "T1552", "playbook-vazamento-de-dado", 82,
                List.of(new RiskFactorMessage("SEVERITY", 70, "CRITICAL (+70)")), List.of("evt-1"), DETECTED,
                COMPUTED);

        AlertCandidate candidate = RiskScoreListener.toCandidate(message);

        assertThat(candidate.severity()).isEqualTo(AlertSeverity.CRITICAL);
        assertThat(candidate.riskScore()).isEqualTo(82);
        assertThat(candidate.riskFactors()).singleElement().satisfies(f -> assertThat(f.points()).isEqualTo(70));
        assertThat(candidate.evidenceEventIds()).containsExactly("evt-1");
        assertThat(candidate.detectedAt()).isEqualTo(DETECTED);
        assertThat(candidate.recommendedPlaybookId()).isEqualTo("playbook-vazamento-de-dado");
    }

    @Test
    void messagesFromBeforePhaseEightFallBackToComputedAtAndNoEvidence() {
        RiskAssessmentMessage message = new RiskAssessmentMessage(UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), "RULE-001", "Falhas", "synthetic-user-01", "corr-1", "HIGH",
                "Credential Access", null, null, 57, List.of(new RiskFactorMessage("SEVERITY", 45, "HIGH")),
                null, null, COMPUTED);

        AlertCandidate candidate = RiskScoreListener.toCandidate(message);

        assertThat(candidate.evidenceEventIds()).isEmpty();
        assertThat(candidate.detectedAt()).isEqualTo(COMPUTED);
        assertThat(candidate.mitreTechnique()).isNull();
    }

    @Test
    void unknownSeverityIsRejected() {
        RiskAssessmentMessage message = new RiskAssessmentMessage(UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), "RULE-001", "Falhas", "u", "c", "EXTREME", "Discovery", null, null, 10,
                List.of(), List.of(), DETECTED, COMPUTED);

        assertThatThrownBy(() -> RiskScoreListener.toCandidate(message)).isInstanceOf(IllegalArgumentException.class);
    }
}
