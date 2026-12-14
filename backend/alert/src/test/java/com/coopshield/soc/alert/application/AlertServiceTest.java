package com.coopshield.soc.alert.application;

import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertCandidate;
import com.coopshield.soc.alert.domain.AlertFixtures;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.alert.domain.AlertStatus;
import com.coopshield.soc.alert.domain.IllegalAlertTransitionException;
import com.coopshield.soc.alert.domain.InvalidAlertCommandException;
import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.audit.domain.AuditEventType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlertServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-24T10:00:30Z");

    private InMemoryAlertRepository repository;
    private RecordingAuditPort audit;
    private AlertService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryAlertRepository();
        audit = new RecordingAuditPort();
        service = new AlertService(repository, audit, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void ingestCreatesANewAlert() {
        Alert alert = service.ingest(AlertFixtures.candidate());

        assertThat(alert.status()).isEqualTo(AlertStatus.NEW);
        assertThat(alert.createdAt()).isEqualTo(NOW);
        assertThat(repository.size()).isEqualTo(1);
    }

    @Test
    void duplicateDeliveriesOfTheSameMatchDoNotCreateDuplicateAlerts() {
        UUID matchId = UUID.randomUUID();
        AlertCandidate first = AlertFixtures.candidate(matchId, 82, AlertSeverity.HIGH);
        AlertCandidate reassessed = AlertFixtures.candidate(matchId, 82, AlertSeverity.HIGH);

        Alert created = service.ingest(first);
        Alert again = service.ingest(first);
        Alert fromReassessment = service.ingest(reassessed);

        assertThat(repository.size()).isEqualTo(1);
        assertThat(again.alertId()).isEqualTo(created.alertId());
        assertThat(fromReassessment.alertId()).isEqualTo(created.alertId());
    }

    @Test
    void concurrentInsertOfTheSameMatchReturnsTheWinningAlert() {
        UUID matchId = UUID.randomUUID();
        Alert winner = Alert.create(AlertFixtures.candidate(matchId, 50, AlertSeverity.MEDIUM), UUID.randomUUID(), NOW);
        InMemoryAlertRepository racingRepository = new InMemoryAlertRepository() {
            private boolean firstLookup = true;

            @Override
            public synchronized Optional<Alert> findByMatchId(UUID id) {
                if (firstLookup) {
                    // Outro consumidor grava o alerta entre a consulta e a insercao.
                    firstLookup = false;
                    super.insertIfAbsent(winner);
                    return Optional.empty();
                }
                return super.findByMatchId(id);
            }
        };
        AlertService racingService = new AlertService(racingRepository, audit, Clock.fixed(NOW, ZoneOffset.UTC));

        Alert result = racingService.ingest(AlertFixtures.candidate(matchId, 50, AlertSeverity.MEDIUM));

        assertThat(result.alertId()).isEqualTo(winner.alertId());
        assertThat(racingRepository.size()).isEqualTo(1);
    }

    @Test
    void manualTransitionsArePersistedAndAuditedWithoutTheReasonText() {
        Alert alert = service.ingest(AlertFixtures.candidate());

        service.transition(alert.alertId(), AlertStatus.ACKNOWLEDGED, null, "synthetic-soc-analyst-01");
        Alert closed = service.transition(alert.alertId(), AlertStatus.FALSE_POSITIVE,
                "Teste autorizado do time de TI", "synthetic-soc-analyst-01");

        assertThat(closed.status()).isEqualTo(AlertStatus.FALSE_POSITIVE);
        assertThat(closed.acknowledgedAt()).isEqualTo(NOW);
        assertThat(audit.events()).hasSize(2).allSatisfy(event -> {
            assertThat(event.eventType()).isEqualTo(AuditEventType.ALERT_STATUS_CHANGED);
            assertThat(event.actor()).isEqualTo("synthetic-soc-analyst-01");
            assertThat(event.details()).containsEntry("alertId", alert.alertId().toString());
            assertThat(event.details().values()).noneMatch(value -> value.contains("Teste autorizado"));
        });
        AuditEvent last = audit.events().get(1);
        assertThat(last.details()).containsEntry("fromStatus", "ACKNOWLEDGED")
                .containsEntry("toStatus", "FALSE_POSITIVE");
    }

    @Test
    void manualEscalationAndManualExitFromEscalatedAreRejected() {
        Alert alert = service.ingest(AlertFixtures.candidate());
        service.transition(alert.alertId(), AlertStatus.ACKNOWLEDGED, null, "ana");

        assertThatThrownBy(() -> service.transition(alert.alertId(), AlertStatus.ESCALATED, null, "ana"))
                .isInstanceOf(IllegalAlertTransitionException.class);

        service.escalate(List.of(alert.alertId()), UUID.randomUUID(), "ana");
        assertThatThrownBy(() -> service.transition(alert.alertId(), AlertStatus.RESOLVED, "fim", "ana"))
                .isInstanceOf(IllegalAlertTransitionException.class);
    }

    @Test
    void illegalTransitionsLeaveTheAlertUntouchedAndUnaudited() {
        Alert alert = service.ingest(AlertFixtures.candidate());

        assertThatThrownBy(() -> service.transition(alert.alertId(), AlertStatus.RESOLVED, "fim", "ana"))
                .isInstanceOf(IllegalAlertTransitionException.class);
        assertThat(repository.findById(alert.alertId())).hasValueSatisfying(a ->
                assertThat(a.status()).isEqualTo(AlertStatus.NEW));
        assertThat(audit.events()).isEmpty();
    }

    @Test
    void unknownAlertIsReported() {
        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> service.transition(unknown, AlertStatus.ACKNOWLEDGED, null, "ana"))
                .isInstanceOf(AlertNotFoundException.class);
        assertThatThrownBy(() -> service.assign(unknown, "ana", "ana")).isInstanceOf(AlertNotFoundException.class);
    }

    @Test
    void assignmentIsAudited() {
        Alert alert = service.ingest(AlertFixtures.candidate());

        Alert assigned = service.assign(alert.alertId(), " synthetic-soc-analyst-01 ", "synthetic-soc-manager-01");

        assertThat(assigned.assignee()).isEqualTo("synthetic-soc-analyst-01");
        assertThat(audit.events()).singleElement().satisfies(event -> {
            assertThat(event.eventType()).isEqualTo(AuditEventType.ALERT_ASSIGNED);
            assertThat(event.actor()).isEqualTo("synthetic-soc-manager-01");
        });
        assertThatThrownBy(() -> service.assign(alert.alertId(), " ", "ana"))
                .isInstanceOf(InvalidAlertCommandException.class);
    }

    @Test
    void loadForEscalationIsAllOrNothing() {
        Alert ready = service.ingest(AlertFixtures.candidate());
        service.transition(ready.alertId(), AlertStatus.ACKNOWLEDGED, null, "ana");
        Alert stillNew = service.ingest(AlertFixtures.candidate());

        assertThatThrownBy(() -> service.loadForEscalation(List.of(ready.alertId(), stillNew.alertId())))
                .isInstanceOf(IllegalAlertTransitionException.class);
        assertThatThrownBy(() -> service.escalate(List.of(ready.alertId(), UUID.randomUUID()), UUID.randomUUID(), "ana"))
                .isInstanceOf(AlertNotFoundException.class);
        assertThatThrownBy(() -> service.loadForEscalation(List.of()))
                .isInstanceOf(InvalidAlertCommandException.class);
        assertThat(repository.findById(ready.alertId())).hasValueSatisfying(a ->
                assertThat(a.status()).isEqualTo(AlertStatus.ACKNOWLEDGED));
    }

    @Test
    void escalateAndResolveByIncidentClosure() {
        Alert a = service.ingest(AlertFixtures.candidate());
        Alert b = service.ingest(AlertFixtures.candidate());
        service.transition(a.alertId(), AlertStatus.ACKNOWLEDGED, null, "ana");
        service.transition(b.alertId(), AlertStatus.ACKNOWLEDGED, null, "ana");
        service.transition(b.alertId(), AlertStatus.IN_TRIAGE, null, "ana");
        UUID incidentId = UUID.randomUUID();

        List<Alert> escalated = service.escalate(List.of(a.alertId(), b.alertId(), a.alertId()), incidentId, "ana");

        assertThat(escalated).hasSize(2).allSatisfy(alert -> {
            assertThat(alert.status()).isEqualTo(AlertStatus.ESCALATED);
            assertThat(alert.incidentId()).isEqualTo(incidentId);
        });

        List<Alert> resolved = service.resolveEscalated(List.of(a.alertId(), b.alertId()), incidentId, "gestor");
        assertThat(resolved).hasSize(2).allSatisfy(alert -> assertThat(alert.status()).isEqualTo(AlertStatus.RESOLVED));
        assertThat(service.resolveEscalated(List.of(a.alertId()), incidentId, "gestor")).isEmpty();
        assertThat(audit.events()).filteredOn(e -> e.details().get("toStatus").equals("RESOLVED")).hasSize(2);
    }

    @Test
    void searchFiltersAndClampsTheLimit() {
        service.ingest(AlertFixtures.candidate(UUID.randomUUID(), 90, AlertSeverity.CRITICAL));
        service.ingest(AlertFixtures.candidate(UUID.randomUUID(), 30, AlertSeverity.LOW));

        assertThat(service.search(null, AlertSeverity.CRITICAL, 10)).hasSize(1);
        assertThat(service.search(AlertStatus.NEW, null, 0)).hasSize(1);
        assertThat(service.search(AlertStatus.RESOLVED, null, 10)).isEmpty();
        assertThat(service.findAll()).hasSize(2);
    }

    @Test
    void staleWritesAreRejected() {
        Alert alert = service.ingest(AlertFixtures.candidate());
        Alert stale = repository.findById(alert.alertId()).orElseThrow();
        service.transition(alert.alertId(), AlertStatus.ACKNOWLEDGED, null, "ana");

        assertThatThrownBy(() -> repository.save(stale.transitionTo(AlertStatus.ACKNOWLEDGED, "bia", null, NOW)))
                .isInstanceOf(ConcurrentAlertUpdateException.class);
    }
}
