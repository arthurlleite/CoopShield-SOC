package com.coopshield.soc.incident.application;

import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.audit.domain.AuditEventType;
import com.coopshield.soc.incident.application.IncidentTestDoubles.FakeLinkedAlerts;
import com.coopshield.soc.incident.application.IncidentTestDoubles.FakePlaybooks;
import com.coopshield.soc.incident.application.IncidentTestDoubles.InMemoryIncidentRepository;
import com.coopshield.soc.incident.application.IncidentTestDoubles.RecordingAudit;
import com.coopshield.soc.incident.application.IncidentTestDoubles.RecordingPublisher;
import com.coopshield.soc.incident.domain.AlertSnapshot;
import com.coopshield.soc.incident.domain.EvidenceType;
import com.coopshield.soc.incident.domain.IllegalIncidentTransitionException;
import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentClassification;
import com.coopshield.soc.incident.domain.IncidentFixtures;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.IncidentStatus;
import com.coopshield.soc.incident.domain.InvalidIncidentCommandException;
import com.coopshield.soc.incident.domain.LinkedAlertStatus;
import com.coopshield.soc.incident.domain.SocMetrics;
import com.coopshield.soc.incident.domain.SocMetricsCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IncidentServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-24T11:00:00Z");

    private InMemoryIncidentRepository repository;
    private FakeLinkedAlerts alerts;
    private FakePlaybooks playbooks;
    private RecordingPublisher publisher;
    private RecordingAudit audit;
    private IncidentService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryIncidentRepository();
        alerts = new FakeLinkedAlerts();
        playbooks = new FakePlaybooks();
        publisher = new RecordingPublisher();
        audit = new RecordingAudit();
        service = new IncidentService(repository, alerts, playbooks, publisher, audit, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private AlertSnapshot acknowledged(String ruleId, IncidentSeverity severity) {
        return alerts.add(IncidentFixtures.snapshot(ruleId, severity, 70, LinkedAlertStatus.ACKNOWLEDGED));
    }

    private Incident created(IncidentSeverity severity) {
        return service.create(List.of(acknowledged("RULE-001", severity).alertId()), null, null, "ana");
    }

    @Test
    void promotingAlertsCreatesTheIncidentEscalatesAlertsAuditsAndPublishes() {
        AlertSnapshot a = acknowledged("RULE-001", IncidentSeverity.HIGH);
        AlertSnapshot b = acknowledged("RULE-003", IncidentSeverity.CRITICAL);

        Incident incident = service.create(List.of(a.alertId(), b.alertId()), "Conta comprometida",
                "synthetic-soc-analyst-01", "ana");

        assertThat(incident.severity()).isEqualTo(IncidentSeverity.CRITICAL);
        assertThat(incident.recommendedPlaybookId()).isEqualTo("playbook-conta-possivelmente-comprometida");
        assertThat(incident.createdAt()).isEqualTo(NOW);
        assertThat(repository.findById(incident.incidentId())).isPresent();
        assertThat(alerts.alerts.values()).allSatisfy(alert ->
                assertThat(alert.status()).isEqualTo(LinkedAlertStatus.ESCALATED));
        assertThat(alerts.incidentByAlert).containsValue(incident.incidentId());
        assertThat(playbooks.lastRuleIds).containsExactlyInAnyOrder("RULE-001", "RULE-003");
        assertThat(playbooks.lastHints).hasSize(2);
        assertThat(audit.events).singleElement().satisfies(event -> {
            assertThat(event.eventType()).isEqualTo(AuditEventType.INCIDENT_CREATED);
            assertThat(event.details()).containsEntry("incidentId", incident.incidentId().toString())
                    .containsEntry("alertCount", "2");
        });
        assertThat(publisher.events).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(IncidentEventType.INCIDENT_CREATED);
            assertThat(event.actor()).isEqualTo("ana");
        });
    }

    @Test
    void invalidPromotionHasNoSideEffects() {
        AlertSnapshot ready = acknowledged("RULE-001", IncidentSeverity.HIGH);
        AlertSnapshot stillNew = alerts.add(IncidentFixtures.snapshot("RULE-002", IncidentSeverity.LOW, 20,
                LinkedAlertStatus.NEW));

        assertThatThrownBy(() -> service.create(List.of(ready.alertId(), stillNew.alertId()), null, null, "ana"))
                .isInstanceOf(AlertNotPromotableException.class);
        assertThatThrownBy(() -> service.create(List.of(UUID.randomUUID()), null, null, "ana"))
                .isInstanceOf(LinkedAlertNotFoundException.class);
        assertThatThrownBy(() -> service.create(List.of(), null, null, "ana"))
                .isInstanceOf(InvalidIncidentCommandException.class);
        assertThatThrownBy(() -> service.create(Collections.nCopies(51, ready.alertId()), null, null, "ana"))
                .isInstanceOf(InvalidIncidentCommandException.class);

        assertThat(repository.findAll()).isEmpty();
        assertThat(alerts.alerts.get(ready.alertId()).status()).isEqualTo(LinkedAlertStatus.ACKNOWLEDGED);
        assertThat(audit.events).isEmpty();
        assertThat(publisher.events).isEmpty();
    }

    @Test
    void fullLifecycleUpToClosureResolvesAlertsAndPublishesEveryStep() {
        Incident incident = created(IncidentSeverity.HIGH);
        UUID id = incident.incidentId();

        service.transition(id, IncidentStatus.INVESTIGATING, null, null, null, "ana", false);
        service.transition(id, IncidentStatus.CONTAINED, "Conta bloqueada", null, null, "ana", false);
        service.transition(id, IncidentStatus.ERADICATED, null, null, null, "ana", false);
        service.transition(id, IncidentStatus.RECOVERED, null, null, null, "ana", false);
        Incident closed = service.transition(id, IncidentStatus.CLOSED, null, IncidentClassification.TRUE_POSITIVE,
                "Credenciais redefinidas e titular validado", "ana", false);

        assertThat(closed.status()).isEqualTo(IncidentStatus.CLOSED);
        assertThat(closed.closedAt()).isEqualTo(NOW);
        assertThat(alerts.alerts.values()).allSatisfy(alert ->
                assertThat(alert.status()).isEqualTo(LinkedAlertStatus.RESOLVED));
        assertThat(publisher.events).extracting(IncidentEvent::type).containsExactly(
                IncidentEventType.INCIDENT_CREATED, IncidentEventType.INCIDENT_STATUS_CHANGED,
                IncidentEventType.INCIDENT_STATUS_CHANGED, IncidentEventType.INCIDENT_STATUS_CHANGED,
                IncidentEventType.INCIDENT_STATUS_CHANGED, IncidentEventType.INCIDENT_CLOSED);
        assertThat(publisher.events.get(5).previousStatus()).isEqualTo(IncidentStatus.RECOVERED);
        AuditEvent closure = audit.events.get(audit.events.size() - 1);
        assertThat(closure.eventType()).isEqualTo(AuditEventType.INCIDENT_CLOSED);
        assertThat(closure.details()).containsEntry("classification", "TRUE_POSITIVE");
        assertThat(audit.events).allSatisfy(event -> assertThat(event.details().values())
                .noneMatch(value -> value.contains("Credenciais redefinidas") || value.contains("Conta bloqueada")));
    }

    @Test
    void closingACriticalIncidentRequiresManagerApprovalAndAuditsTheDenial() {
        Incident incident = created(IncidentSeverity.CRITICAL);
        service.transition(incident.incidentId(), IncidentStatus.INVESTIGATING, null, null, null, "ana", false);

        assertThatThrownBy(() -> service.transition(incident.incidentId(), IncidentStatus.CLOSED, null,
                IncidentClassification.FALSE_POSITIVE, "Teste autorizado", "ana", false))
                .isInstanceOf(IncidentClosureNotPermittedException.class);
        assertThat(audit.events).last().satisfies(event -> {
            assertThat(event.eventType()).isEqualTo(AuditEventType.AUTHORIZATION_DENIED);
            assertThat(event.details()).containsEntry("action", "CLOSE_CRITICAL_INCIDENT");
        });
        assertThat(repository.findById(incident.incidentId()).orElseThrow().status())
                .isEqualTo(IncidentStatus.INVESTIGATING);

        Incident closed = service.transition(incident.incidentId(), IncidentStatus.CLOSED, null,
                IncidentClassification.FALSE_POSITIVE, "Teste autorizado", "gestor", true);
        assertThat(closed.status()).isEqualTo(IncidentStatus.CLOSED);
    }

    @Test
    void nonCriticalIncidentCanBeClosedByAnAnalyst() {
        Incident incident = created(IncidentSeverity.HIGH);
        service.transition(incident.incidentId(), IncidentStatus.INVESTIGATING, null, null, null, "ana", false);

        assertThat(service.transition(incident.incidentId(), IncidentStatus.CLOSED, null,
                IncidentClassification.BENIGN_POSITIVE, "Atividade autorizada", "ana", false).status())
                .isEqualTo(IncidentStatus.CLOSED);
    }

    @Test
    void illegalTransitionIsRejectedWithoutSideEffects() {
        Incident incident = created(IncidentSeverity.LOW);
        int auditBefore = audit.events.size();

        assertThatThrownBy(() -> service.transition(incident.incidentId(), IncidentStatus.RECOVERED, null, null, null,
                "ana", false)).isInstanceOf(IllegalIncidentTransitionException.class);
        assertThat(audit.events).hasSize(auditBefore);
        assertThat(publisher.events).hasSize(1);
    }

    @Test
    void notesEvidenceAndAssignmentAreAuditedWithoutFreeText() {
        Incident incident = created(IncidentSeverity.MEDIUM);
        UUID id = incident.incidentId();

        service.addNote(id, "Usuario confirmou que nao reconhece o acesso", "ana");
        service.addEvidence(id, EvidenceType.ANALYST_ARTIFACT, "log-audit-42", "Relatorio", "ana");
        Incident assigned = service.assign(id, "bia", "gestor");

        assertThat(assigned.assignee()).isEqualTo("bia");
        assertThat(audit.events).extracting(AuditEvent::eventType).containsSubsequence(
                AuditEventType.INCIDENT_NOTE_ADDED, AuditEventType.INCIDENT_EVIDENCE_ADDED,
                AuditEventType.INCIDENT_ASSIGNED);
        assertThat(audit.events).allSatisfy(event -> assertThat(event.details().values())
                .noneMatch(value -> value.contains("nao reconhece")));
        assertThat(publisher.events).extracting(IncidentEvent::type).contains(IncidentEventType.INCIDENT_NOTE_ADDED,
                IncidentEventType.INCIDENT_EVIDENCE_ADDED, IncidentEventType.INCIDENT_ASSIGNED);
    }

    @Test
    void unknownIncidentIsReported() {
        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> service.addNote(unknown, "nota", "ana")).isInstanceOf(IncidentNotFoundException.class);
        assertThatThrownBy(() -> service.recommendations(unknown)).isInstanceOf(IncidentNotFoundException.class);
    }

    @Test
    void recommendationsUseTheIncidentRulesAndRecommendedPlaybook() {
        Incident incident = created(IncidentSeverity.HIGH);

        List<RecommendedPlaybook> recommendations = service.recommendations(incident.incidentId());

        assertThat(recommendations).extracting(RecommendedPlaybook::playbookId)
                .containsExactly("playbook-conta-possivelmente-comprometida");
        assertThat(playbooks.lastRuleIds).containsExactly("RULE-001");
        assertThat(playbooks.lastHints).containsExactly("playbook-conta-possivelmente-comprometida");
    }

    @Test
    void executingAPlaybookStepIsSimulatedRecordedAuditedAndPublished() {
        Incident incident = created(IncidentSeverity.HIGH);
        UUID id = incident.incidentId();

        assertThatThrownBy(() -> service.executePlaybookStep(id, "playbook-conta-possivelmente-comprometida",
                "bloquear-conta", "ana")).isInstanceOf(IllegalIncidentTransitionException.class);

        service.transition(id, IncidentStatus.INVESTIGATING, null, null, null, "ana", false);
        Incident updated = service.executePlaybookStep(id, "playbook-conta-possivelmente-comprometida",
                "bloquear-conta", "ana");

        assertThat(updated.playbookExecutions()).singleElement().satisfies(execution -> {
            assertThat(execution.simulated()).isTrue();
            assertThat(execution.outcome()).contains("Nenhuma ação real");
            assertThat(execution.executedBy()).isEqualTo("ana");
        });
        assertThat(audit.events).last().satisfies(event -> {
            assertThat(event.eventType()).isEqualTo(AuditEventType.PLAYBOOK_STEP_EXECUTED);
            assertThat(event.details()).containsEntry("simulated", "true").containsEntry("stepId", "bloquear-conta");
        });
        assertThat(publisher.events).last()
                .satisfies(event -> assertThat(event.type()).isEqualTo(IncidentEventType.PLAYBOOK_STEP_EXECUTED));

        assertThatThrownBy(() -> service.executePlaybookStep(id, "playbook-conta-possivelmente-comprometida",
                "bloquear-conta", "ana")).isInstanceOf(IllegalIncidentTransitionException.class);
        assertThatThrownBy(() -> service.executePlaybookStep(id, "playbook-x", "passo", "ana"))
                .isInstanceOf(UnknownPlaybookStepException.class);
    }

    @Test
    void searchFiltersAndClamps() {
        created(IncidentSeverity.HIGH);
        created(IncidentSeverity.LOW);

        assertThat(service.search(null, IncidentSeverity.HIGH, 10)).hasSize(1);
        assertThat(service.search(IncidentStatus.OPEN, null, 0)).hasSize(1);
        assertThat(service.findAll()).hasSize(2);
    }

    @Test
    void metricsServiceCombinesAlertsAndIncidents() {
        created(IncidentSeverity.CRITICAL);
        acknowledged("RULE-004", IncidentSeverity.MEDIUM);
        SocMetricsService metricsService = new SocMetricsService(repository, alerts, new SocMetricsCalculator(),
                Clock.fixed(NOW, ZoneOffset.UTC));

        SocMetrics metrics = metricsService.current();

        assertThat(metrics.generatedAt()).isEqualTo(NOW);
        assertThat(metrics.activeAlerts()).isEqualTo(1);
        assertThat(metrics.openIncidents()).isEqualTo(1);
        assertThat(metrics.criticalOpenIncidents()).isEqualTo(1);
        assertThat(metrics.alertsByStatus()).containsEntry("ESCALATED", 1L);
    }
}
