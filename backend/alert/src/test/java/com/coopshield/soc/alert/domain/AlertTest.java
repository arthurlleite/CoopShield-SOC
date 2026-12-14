package com.coopshield.soc.alert.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlertTest {

    private static final Instant T1 = Instant.parse("2026-08-24T10:01:00Z");
    private static final Instant T2 = Instant.parse("2026-08-24T10:05:00Z");
    private static final Instant T3 = Instant.parse("2026-08-24T10:30:00Z");

    @Test
    void newAlertCarriesExplainabilityAndDerivedPriority() {
        AlertCandidate candidate = AlertFixtures.candidate(UUID.randomUUID(), 65, AlertSeverity.HIGH);
        Alert alert = Alert.create(candidate, UUID.randomUUID(), AlertFixtures.CREATED_AT);

        assertThat(alert.status()).isEqualTo(AlertStatus.NEW);
        assertThat(alert.priority()).isEqualTo(AlertPriority.P2);
        assertThat(alert.riskFactors()).isEqualTo(candidate.riskFactors());
        assertThat(alert.evidenceEventIds()).isEqualTo(candidate.evidenceEventIds());
        assertThat(alert.recommendedPlaybookId()).isEqualTo("playbook-conta-possivelmente-comprometida");
        assertThat(alert.detectedAt()).isEqualTo(AlertFixtures.DETECTED_AT);
        assertThat(alert.history()).isEmpty();
        assertThat(alert.acknowledgedAt()).isNull();
        assertThat(alert.version()).isNull();
    }

    @Test
    void timestampsFollowTheLifecycle() {
        Alert acknowledged = AlertFixtures.newAlert().transitionTo(AlertStatus.ACKNOWLEDGED, "ana", null, T1);
        Alert triaged = acknowledged.transitionTo(AlertStatus.IN_TRIAGE, "ana", null, T2);
        Alert resolved = triaged.transitionTo(AlertStatus.RESOLVED, "ana", "Contido pelo titular", T3);

        assertThat(acknowledged.acknowledgedAt()).isEqualTo(T1);
        assertThat(resolved.acknowledgedAt()).isEqualTo(T1);
        assertThat(resolved.resolvedAt()).isEqualTo(T3);
        assertThat(resolved.updatedAt()).isEqualTo(T3);
        assertThat(resolved.history()).hasSize(3);

        Alert reopened = resolved.transitionTo(AlertStatus.IN_TRIAGE, "gestor", "Nova evidencia", T3.plusSeconds(60));
        assertThat(reopened.resolvedAt()).isNull();
        assertThat(reopened.acknowledgedAt()).isEqualTo(T1);
    }

    @Test
    void reasonIsStrippedAndBlankOptionalReasonBecomesNull() {
        Alert acknowledged = AlertFixtures.newAlert().transitionTo(AlertStatus.ACKNOWLEDGED, "ana", "   ", T1);
        assertThat(acknowledged.history().get(0).reason()).isNull();

        Alert fp = acknowledged.transitionTo(AlertStatus.FALSE_POSITIVE, "ana", "  teste interno  ", T2);
        assertThat(fp.history().get(1).reason()).isEqualTo("teste interno");
    }

    @Test
    void escalationLinksTheIncidentAndIncidentClosureResolves() {
        UUID incidentId = UUID.randomUUID();
        Alert escalated = AlertFixtures.alertIn(AlertStatus.IN_TRIAGE).escalate(incidentId, "ana", T2);

        assertThat(escalated.status()).isEqualTo(AlertStatus.ESCALATED);
        assertThat(escalated.incidentId()).isEqualTo(incidentId);
        assertThat(escalated.history()).last()
                .satisfies(entry -> assertThat(entry.reason()).contains(incidentId.toString()));

        Alert resolved = escalated.resolveByIncident(incidentId, "gestor", T3);
        assertThat(resolved.status()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(resolved.resolvedAt()).isEqualTo(T3);
        assertThat(resolved.incidentId()).isEqualTo(incidentId);
    }

    @Test
    void incidentClosureOfAnotherIncidentIsRejected() {
        Alert escalated = AlertFixtures.alertIn(AlertStatus.ACKNOWLEDGED).escalate(UUID.randomUUID(), "ana", T2);

        assertThatThrownBy(() -> escalated.resolveByIncident(UUID.randomUUID(), "ana", T3))
                .isInstanceOf(IllegalAlertTransitionException.class);
        assertThatThrownBy(() -> AlertFixtures.alertIn(AlertStatus.IN_TRIAGE)
                .resolveByIncident(UUID.randomUUID(), "ana", T3))
                .isInstanceOf(IllegalAlertTransitionException.class);
    }

    @Test
    void newAlertCannotBeEscalatedWithoutAcknowledgement() {
        assertThatThrownBy(() -> AlertFixtures.newAlert().escalate(UUID.randomUUID(), "ana", T1))
                .isInstanceOf(IllegalAlertTransitionException.class);
    }

    @ParameterizedTest
    @EnumSource(AlertStatus.class)
    void assignmentOnlyWhileTheAlertIsActive(AlertStatus status) {
        Alert alert = AlertFixtures.alertIn(status);
        if (status.active()) {
            Alert assigned = alert.assignTo("synthetic-soc-analyst-01", T3);
            assertThat(assigned.assignee()).isEqualTo("synthetic-soc-analyst-01");
            assertThat(assigned.status()).isEqualTo(status);
            assertThat(assigned.updatedAt()).isEqualTo(T3);
        } else {
            assertThatThrownBy(() -> alert.assignTo("synthetic-soc-analyst-01", T3))
                    .isInstanceOf(IllegalAlertTransitionException.class);
        }
    }

    @Test
    void rejectsScoresOutsideTheRange() {
        assertThatThrownBy(() -> Alert.create(AlertFixtures.candidate(UUID.randomUUID(), 101, AlertSeverity.LOW),
                UUID.randomUUID(), T1)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "score {0} -> {1}")
    @CsvSource({"100,P1", "80,P1", "79,P2", "60,P2", "59,P3", "40,P3", "39,P4", "0,P4"})
    void priorityBandsAreDeterministic(int score, AlertPriority expected) {
        assertThat(AlertPriority.fromScore(score)).isEqualTo(expected);
    }

    @Test
    void priorityRejectsOutOfRangeScores() {
        assertThatThrownBy(() -> AlertPriority.fromScore(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AlertPriority.fromScore(101)).isInstanceOf(IllegalArgumentException.class);
    }
}
