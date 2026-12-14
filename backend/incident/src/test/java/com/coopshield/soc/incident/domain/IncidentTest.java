package com.coopshield.soc.incident.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.coopshield.soc.incident.domain.IncidentFixtures.T0;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IncidentTest {

    private static final Instant LATER = T0.plusSeconds(3600);

    @Test
    void openingAggregatesAlertsIntoSeverityRulesEvidenceAndTimeline() {
        AlertSnapshot high = IncidentFixtures.snapshot("RULE-003", IncidentSeverity.HIGH, 70,
                LinkedAlertStatus.ACKNOWLEDGED);
        AlertSnapshot critical = IncidentFixtures.snapshot("RULE-001", IncidentSeverity.CRITICAL, 90,
                LinkedAlertStatus.IN_TRIAGE);

        Incident incident = Incident.open(UUID.randomUUID(), "  ", List.of(high, critical), "playbook-x",
                " synthetic-soc-analyst-01 ", "ana", T0);

        assertThat(incident.status()).isEqualTo(IncidentStatus.OPEN);
        assertThat(incident.severity()).isEqualTo(IncidentSeverity.CRITICAL);
        assertThat(incident.title()).isEqualTo("Incidente: Regra RULE-001");
        assertThat(incident.ruleIds()).containsExactly("RULE-001", "RULE-003");
        assertThat(incident.alertIds()).containsExactly(high.alertId(), critical.alertId());
        assertThat(incident.correlationIds()).containsExactly("corr-RULE-001", "corr-RULE-003");
        assertThat(incident.affectedUserIds()).containsExactly("synthetic-user-01");
        assertThat(incident.assignee()).isEqualTo("synthetic-soc-analyst-01");
        assertThat(incident.recommendedPlaybookId()).isEqualTo("playbook-x");
        assertThat(incident.evidence()).extracting(Evidence::type).containsExactly(
                EvidenceType.ALERT, EvidenceType.SECURITY_EVENT, EvidenceType.ALERT, EvidenceType.SECURITY_EVENT);
        assertThat(incident.timeline()).extracting(TimelineEntry::type)
                .containsExactly(TimelineEntryType.CREATED, TimelineEntryType.ASSIGNED);
        assertThat(incident.createdBy()).isEqualTo("ana");
    }

    @Test
    void explicitTitleIsKeptAndInvalidTitlesRejected() {
        AlertSnapshot alert = IncidentFixtures.snapshot("RULE-001", IncidentSeverity.LOW);
        assertThat(Incident.open(UUID.randomUUID(), " Conta comprometida ", List.of(alert), null, null, "ana", T0)
                .title()).isEqualTo("Conta comprometida");
        assertThatThrownBy(() -> Incident.open(UUID.randomUUID(), "x".repeat(201), List.of(alert), null, null,
                "ana", T0)).isInstanceOf(InvalidIncidentCommandException.class);
        assertThatThrownBy(() -> Incident.open(UUID.randomUUID(), null, List.of(), null, null, "ana", T0))
                .isInstanceOf(InvalidIncidentCommandException.class);
    }

    @Test
    void fullTruePositiveLifecycleSetsContainmentAndClosureTimestamps() {
        Incident incident = IncidentFixtures.openIncident(IncidentSeverity.HIGH)
                .transitionTo(IncidentStatus.INVESTIGATING, "ana", null, null, null, T0.plusSeconds(100))
                .transitionTo(IncidentStatus.CONTAINED, "ana", null, null, null, T0.plusSeconds(200))
                .transitionTo(IncidentStatus.ERADICATED, "ana", null, null, null, T0.plusSeconds(300))
                .transitionTo(IncidentStatus.RECOVERED, "ana", null, null, null, T0.plusSeconds(400))
                .transitionTo(IncidentStatus.CLOSED, "gestor", null, IncidentClassification.TRUE_POSITIVE,
                        "  Credenciais redefinidas  ", LATER);

        assertThat(incident.containedAt()).isEqualTo(T0.plusSeconds(200));
        assertThat(incident.closedAt()).isEqualTo(LATER);
        assertThat(incident.classification()).isEqualTo(IncidentClassification.TRUE_POSITIVE);
        assertThat(incident.resolutionSummary()).isEqualTo("Credenciais redefinidas");
        assertThat(incident.timeline()).last().satisfies(e -> assertThat(e.message()).contains("TRUE_POSITIVE"));
    }

    @Test
    void closingRequiresClassificationAndSummary() {
        Incident investigating = IncidentFixtures.incidentIn(IncidentStatus.INVESTIGATING);

        assertThatThrownBy(() -> investigating.transitionTo(IncidentStatus.CLOSED, "ana", null, null, "Resumo", LATER))
                .isInstanceOf(InvalidIncidentCommandException.class).hasMessageContaining("classification");
        assertThatThrownBy(() -> investigating.transitionTo(IncidentStatus.CLOSED, "ana", null,
                IncidentClassification.FALSE_POSITIVE, " ", LATER))
                .isInstanceOf(InvalidIncidentCommandException.class).hasMessageContaining("resolutionSummary");
    }

    @Test
    void truePositiveCannotSkipContainmentAndRecoveredMustBeTruePositive() {
        assertThatThrownBy(() -> IncidentFixtures.incidentIn(IncidentStatus.INVESTIGATING).transitionTo(
                IncidentStatus.CLOSED, "ana", null, IncidentClassification.TRUE_POSITIVE, "Resumo", LATER))
                .isInstanceOf(IllegalIncidentTransitionException.class);
        assertThatThrownBy(() -> IncidentFixtures.incidentIn(IncidentStatus.RECOVERED).transitionTo(
                IncidentStatus.CLOSED, "ana", null, IncidentClassification.BENIGN_POSITIVE, "Resumo", LATER))
                .isInstanceOf(IllegalIncidentTransitionException.class);
        assertThat(IncidentFixtures.incidentIn(IncidentStatus.INVESTIGATING).transitionTo(IncidentStatus.CLOSED,
                "ana", null, IncidentClassification.BENIGN_POSITIVE, "Teste autorizado", LATER).status())
                .isEqualTo(IncidentStatus.CLOSED);
    }

    @Test
    void notesAreAllowedEvenAfterClosureButMustNotBeBlank() {
        Incident closed = IncidentFixtures.incidentIn(IncidentStatus.CLOSED);

        Incident withNote = closed.addNote("  Licao aprendida: reforcar MFA  ", "ana", LATER);

        assertThat(withNote.timeline()).last().satisfies(entry -> {
            assertThat(entry.type()).isEqualTo(TimelineEntryType.NOTE);
            assertThat(entry.message()).isEqualTo("Licao aprendida: reforcar MFA");
            assertThat(entry.actor()).isEqualTo("ana");
        });
        assertThatThrownBy(() -> closed.addNote(" ", "ana", LATER)).isInstanceOf(InvalidIncidentCommandException.class);
    }

    @Test
    void evidenceRules() {
        Incident open = IncidentFixtures.openIncident(IncidentSeverity.MEDIUM);

        Incident withEvidence = open.addEvidence(EvidenceType.ANALYST_ARTIFACT, "log-audit-123",
                "Relatorio de auditoria de logs", "ana", LATER);
        assertThat(withEvidence.evidence()).hasSize(open.evidence().size() + 1);
        assertThat(withEvidence.timeline()).last()
                .satisfies(entry -> assertThat(entry.type()).isEqualTo(TimelineEntryType.EVIDENCE_ADDED));

        assertThatThrownBy(() -> open.addEvidence(EvidenceType.ALERT, "x", "y", "ana", LATER))
                .isInstanceOf(InvalidIncidentCommandException.class);
        assertThatThrownBy(() -> open.addEvidence(EvidenceType.SECURITY_EVENT, " ", "y", "ana", LATER))
                .isInstanceOf(InvalidIncidentCommandException.class);
        assertThatThrownBy(() -> IncidentFixtures.incidentIn(IncidentStatus.CLOSED)
                .addEvidence(EvidenceType.SECURITY_EVENT, "evt", "y", "ana", LATER))
                .isInstanceOf(IllegalIncidentTransitionException.class);
    }

    @Test
    void assignmentIsRecordedAndRejectedWhenClosed() {
        Incident assigned = IncidentFixtures.openIncident(IncidentSeverity.LOW).assignTo(" bia ", "ana", LATER);
        assertThat(assigned.assignee()).isEqualTo("bia");
        assertThat(assigned.timeline()).last()
                .satisfies(entry -> assertThat(entry.type()).isEqualTo(TimelineEntryType.ASSIGNED));

        assertThatThrownBy(() -> IncidentFixtures.incidentIn(IncidentStatus.CLOSED).assignTo("bia", "ana", LATER))
                .isInstanceOf(IllegalIncidentTransitionException.class);
        assertThatThrownBy(() -> IncidentFixtures.openIncident(IncidentSeverity.LOW).assignTo(" ", "ana", LATER))
                .isInstanceOf(InvalidIncidentCommandException.class);
    }

    @ParameterizedTest
    @EnumSource(IncidentStatus.class)
    void playbookStepsOnlyDuringActiveHandling(IncidentStatus status) {
        Incident incident = IncidentFixtures.incidentIn(status);
        PlaybookExecution execution = IncidentFixtures.execution("playbook-a", "bloquear-conta");

        if (status.acceptsResponseActions()) {
            Incident updated = incident.recordPlaybookExecution(execution, LATER);
            assertThat(updated.playbookExecutions()).containsExactly(execution);
            assertThat(updated.hasExecuted("playbook-a", "bloquear-conta")).isTrue();
            assertThat(updated.timeline()).last().satisfies(entry -> {
                assertThat(entry.type()).isEqualTo(TimelineEntryType.PLAYBOOK_STEP_EXECUTED);
                assertThat(entry.message()).contains("[SIMULADO]");
            });
        } else {
            assertThatThrownBy(() -> incident.recordPlaybookExecution(execution, LATER))
                    .isInstanceOf(IllegalIncidentTransitionException.class);
        }
    }

    @Test
    void theSameStepCannotBeExecutedTwice() {
        Incident incident = IncidentFixtures.incidentIn(IncidentStatus.INVESTIGATING)
                .recordPlaybookExecution(IncidentFixtures.execution("playbook-a", "bloquear-conta"), LATER);

        assertThatThrownBy(() -> incident.recordPlaybookExecution(
                IncidentFixtures.execution("playbook-a", "bloquear-conta"), LATER))
                .isInstanceOf(IllegalIncidentTransitionException.class);
        assertThat(incident.recordPlaybookExecution(IncidentFixtures.execution("playbook-b", "bloquear-conta"), LATER)
                .playbookExecutions()).hasSize(2);
    }

    @Test
    void executionsAreAlwaysSimulated() {
        assertThatThrownBy(() -> new PlaybookExecution(UUID.randomUUID(), "p", "s", "t", "CONTAINMENT",
                "BLOCK_ACCOUNT", true, false, "real", "ana", LATER)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void maxSeverity() {
        assertThat(IncidentSeverity.max(List.of(IncidentSeverity.LOW, IncidentSeverity.HIGH, IncidentSeverity.MEDIUM)))
                .isEqualTo(IncidentSeverity.HIGH);
        assertThatThrownBy(() -> IncidentSeverity.max(List.of())).isInstanceOf(IllegalArgumentException.class);
    }
}
