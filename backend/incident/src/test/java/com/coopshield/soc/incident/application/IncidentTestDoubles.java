package com.coopshield.soc.incident.application;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.incident.domain.AlertSnapshot;
import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.IncidentStatus;
import com.coopshield.soc.incident.domain.LinkedAlertStatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Fakes em memoria das portas de {@link IncidentService}. */
final class IncidentTestDoubles {

    private IncidentTestDoubles() {
    }

    static final class InMemoryIncidentRepository implements IncidentRepository {

        private final Map<UUID, Incident> incidents = new LinkedHashMap<>();

        @Override
        public Incident save(Incident incident) {
            Incident stored = incidents.get(incident.incidentId());
            if (stored != null && !Objects.equals(stored.version(), incident.version())) {
                throw new ConcurrentIncidentUpdateException("stale", null);
            }
            Incident saved = withVersion(incident, stored == null ? 0L : stored.version() + 1);
            incidents.put(saved.incidentId(), saved);
            return saved;
        }

        @Override
        public Optional<Incident> findById(UUID incidentId) {
            return Optional.ofNullable(incidents.get(incidentId));
        }

        @Override
        public List<Incident> search(IncidentStatus status, IncidentSeverity severity, int limit) {
            return incidents.values().stream()
                    .filter(i -> status == null || i.status() == status)
                    .filter(i -> severity == null || i.severity() == severity)
                    .sorted(Comparator.comparing(Incident::createdAt).reversed())
                    .limit(limit).toList();
        }

        @Override
        public List<Incident> findAll() {
            return List.copyOf(incidents.values());
        }

        private static Incident withVersion(Incident i, Long version) {
            return new Incident(i.incidentId(), i.title(), i.severity(), i.status(), i.classification(),
                    i.resolutionSummary(), i.alertIds(), i.ruleIds(), i.affectedUserIds(), i.correlationIds(),
                    i.assignee(), i.recommendedPlaybookId(), i.evidence(), i.timeline(), i.playbookExecutions(),
                    i.createdBy(), i.createdAt(), i.updatedAt(), i.containedAt(), i.closedAt(), version);
        }
    }

    /** Alertas em memoria com as mesmas regras de promocao do modulo alert. */
    static final class FakeLinkedAlerts implements LinkedAlertsPort {

        final Map<UUID, AlertSnapshot> alerts = new LinkedHashMap<>();
        final Map<UUID, UUID> incidentByAlert = new LinkedHashMap<>();

        AlertSnapshot add(AlertSnapshot snapshot) {
            alerts.put(snapshot.alertId(), snapshot);
            return snapshot;
        }

        @Override
        public List<AlertSnapshot> loadForEscalation(List<UUID> alertIds) {
            List<AlertSnapshot> result = new ArrayList<>();
            for (UUID id : alertIds.stream().distinct().toList()) {
                AlertSnapshot alert = alerts.get(id);
                if (alert == null) {
                    throw new LinkedAlertNotFoundException(id);
                }
                if (alert.status() != LinkedAlertStatus.ACKNOWLEDGED && alert.status() != LinkedAlertStatus.IN_TRIAGE) {
                    throw new AlertNotPromotableException("Alert " + id + " in status " + alert.status());
                }
                result.add(alert);
            }
            return result;
        }

        @Override
        public void escalate(List<UUID> alertIds, UUID incidentId, String actor) {
            for (AlertSnapshot alert : loadForEscalation(alertIds)) {
                alerts.put(alert.alertId(), withStatus(alert, LinkedAlertStatus.ESCALATED));
                incidentByAlert.put(alert.alertId(), incidentId);
            }
        }

        @Override
        public void resolve(List<UUID> alertIds, UUID incidentId, String actor) {
            for (UUID id : alertIds) {
                AlertSnapshot alert = alerts.get(id);
                if (alert.status() == LinkedAlertStatus.ESCALATED && incidentId.equals(incidentByAlert.get(id))) {
                    alerts.put(id, withStatus(alert, LinkedAlertStatus.RESOLVED));
                }
            }
        }

        @Override
        public List<AlertSnapshot> findAll() {
            return List.copyOf(alerts.values());
        }

        private static AlertSnapshot withStatus(AlertSnapshot a, LinkedAlertStatus status) {
            return new AlertSnapshot(a.alertId(), a.ruleId(), a.ruleName(), a.actorUserId(), a.correlationId(),
                    a.severity(), status, a.riskScore(), a.evidenceEventIds(), a.recommendedPlaybookId(),
                    a.detectedAt(), a.createdAt(), a.acknowledgedAt(), a.resolvedAt());
        }
    }

    /** Catalogo minimo: um playbook com um passo automatizado e um manual. */
    static final class FakePlaybooks implements PlaybookPort {

        Collection<String> lastRuleIds = List.of();
        Collection<String> lastHints = List.of();

        @Override
        public List<RecommendedPlaybook> recommend(Collection<String> ruleIds, Collection<String> hintedPlaybookIds) {
            lastRuleIds = List.copyOf(ruleIds);
            lastHints = List.copyOf(hintedPlaybookIds);
            if (!ruleIds.contains("RULE-001")) {
                return List.of();
            }
            return List.of(new RecommendedPlaybook(1, "playbook-conta-possivelmente-comprometida", "Conta",
                    "Descricao", List.of("T1078"), List.of("RULE-001"), hintedPlaybookIds.size(), "Cobre RULE-001",
                    List.of(new RecommendedPlaybook.Step("bloquear-conta", 1, "CONTAINMENT", "BLOCK_ACCOUNT", true,
                            "Bloquear conta (simulado)", "Bloquear"))));
        }

        @Override
        public SimulatedPlaybookStep simulate(String playbookId, String stepId) {
            if (!playbookId.equals("playbook-conta-possivelmente-comprometida") || !stepId.equals("bloquear-conta")) {
                throw new UnknownPlaybookStepException(playbookId + "/" + stepId);
            }
            return new SimulatedPlaybookStep(playbookId, "Conta", stepId, "Bloquear conta (simulado)", "CONTAINMENT",
                    "BLOCK_ACCOUNT", true, "[SIMULADO] Bloqueio temporario. Nenhuma acao real foi executada.");
        }
    }

    static final class RecordingPublisher implements IncidentEventPublisher {

        final List<IncidentEvent> events = new ArrayList<>();

        @Override
        public void publish(IncidentEvent event) {
            events.add(event);
        }
    }

    static final class RecordingAudit implements AuditPort {

        final List<AuditEvent> events = new ArrayList<>();

        @Override
        public void record(AuditEvent event) {
            events.add(event);
        }
    }
}
