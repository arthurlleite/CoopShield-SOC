package com.coopshield.soc.incident.application;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.audit.domain.AuditEventType;
import com.coopshield.soc.incident.domain.AlertSnapshot;
import com.coopshield.soc.incident.domain.EvidenceType;
import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentClassification;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.IncidentStatus;
import com.coopshield.soc.incident.domain.InvalidIncidentCommandException;
import com.coopshield.soc.incident.domain.PlaybookExecution;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Casos de uso de incidentes (UC-10 a UC-13): promocao de alertas, ciclo de
 * vida, atribuicao, notas, evidencias, recomendacao e execucao simulada de
 * playbooks. Cada acao e (1) persistida, (2) registrada na linha do tempo
 * pelo dominio, (3) auditada apenas com identificadores e estados - nunca
 * com texto livre de notas/resumos - e (4) publicada em
 * {@code security.incidents}.
 *
 * <p>Sem transacoes multi-documento: a promocao valida todos os alertas
 * antes de gravar qualquer coisa, grava o incidente e so entao marca os
 * alertas como ESCALATED - ver docs/adr/ADR-017-alertas-incidentes-playbooks.md.
 */
public class IncidentService {

    public static final int MAX_SEARCH_LIMIT = 500;
    public static final int MAX_ALERTS_PER_INCIDENT = 50;

    private final IncidentRepository repository;
    private final LinkedAlertsPort alerts;
    private final PlaybookPort playbooks;
    private final IncidentEventPublisher publisher;
    private final AuditPort auditPort;
    private final Clock clock;

    public IncidentService(IncidentRepository repository, LinkedAlertsPort alerts, PlaybookPort playbooks,
                           IncidentEventPublisher publisher, AuditPort auditPort, Clock clock) {
        this.repository = repository;
        this.alerts = alerts;
        this.playbooks = playbooks;
        this.publisher = publisher;
        this.auditPort = auditPort;
        this.clock = clock;
    }

    /** Promove um ou mais alertas a um novo incidente (RF-12). */
    public Incident create(List<UUID> alertIds, String title, String assignee, String actor) {
        if (alertIds == null || alertIds.isEmpty() || alertIds.size() > MAX_ALERTS_PER_INCIDENT) {
            throw new InvalidIncidentCommandException(
                    "between 1 and " + MAX_ALERTS_PER_INCIDENT + " alerts are required");
        }
        List<AlertSnapshot> snapshots = alerts.loadForEscalation(alertIds);
        List<RecommendedPlaybook> recommendations = playbooks.recommend(
                snapshots.stream().map(AlertSnapshot::ruleId).toList(), hints(snapshots));
        String recommendedPlaybookId = recommendations.isEmpty() ? null : recommendations.get(0).playbookId();
        Instant now = clock.instant();

        Incident incident = repository.save(Incident.open(UUID.randomUUID(), title, snapshots, recommendedPlaybookId,
                assignee, actor, now));
        alerts.escalate(incident.alertIds(), incident.incidentId(), actor);

        audit(AuditEventType.INCIDENT_CREATED, actor, incident, Map.of(
                "alertCount", String.valueOf(incident.alertIds().size()),
                "severity", incident.severity().name()));
        publish(IncidentEventType.INCIDENT_CREATED, incident, null, actor, now);
        return incident;
    }

    public Optional<Incident> find(UUID incidentId) {
        return repository.findById(incidentId);
    }

    public List<Incident> search(IncidentStatus status, IncidentSeverity severity, int limit) {
        return repository.search(status, severity, Math.max(1, Math.min(MAX_SEARCH_LIMIT, limit)));
    }

    public List<Incident> findAll() {
        return repository.findAll();
    }

    /**
     * Transicao do ciclo de vida. Encerrar um incidente CRITICAL exige o
     * perfil SOC_MANAGER ({@code managerApproval}) - aprovacao de
     * encerramentos, docs/architecture/roles-permissions.md. Ao encerrar, os
     * alertas ainda ESCALATED para este incidente passam a RESOLVED.
     */
    public Incident transition(UUID incidentId, IncidentStatus target, String reason,
                               IncidentClassification classification, String resolutionSummary, String actor,
                               boolean managerApproval) {
        Objects.requireNonNull(target, "target must not be null");
        Incident current = load(incidentId);
        if (target == IncidentStatus.CLOSED && current.severity() == IncidentSeverity.CRITICAL && !managerApproval) {
            auditPort.record(AuditEvent.of(AuditEventType.AUTHORIZATION_DENIED, actor, Map.of(
                    "incidentId", incidentId.toString(),
                    "action", "CLOSE_CRITICAL_INCIDENT")));
            throw new IncidentClosureNotPermittedException(incidentId);
        }
        Instant now = clock.instant();
        Incident updated = repository.save(current.transitionTo(target, actor, reason, classification,
                resolutionSummary, now));

        if (target == IncidentStatus.CLOSED) {
            alerts.resolve(updated.alertIds(), updated.incidentId(), actor);
            audit(AuditEventType.INCIDENT_CLOSED, actor, updated, Map.of(
                    "fromStatus", current.status().name(),
                    "classification", updated.classification().name()));
            publish(IncidentEventType.INCIDENT_CLOSED, updated, current.status(), actor, now);
        } else {
            audit(AuditEventType.INCIDENT_STATUS_CHANGED, actor, updated, Map.of(
                    "fromStatus", current.status().name(),
                    "toStatus", updated.status().name()));
            publish(IncidentEventType.INCIDENT_STATUS_CHANGED, updated, current.status(), actor, now);
        }
        return updated;
    }

    public Incident assign(UUID incidentId, String assignee, String actor) {
        Instant now = clock.instant();
        Incident updated = repository.save(load(incidentId).assignTo(assignee, actor, now));
        audit(AuditEventType.INCIDENT_ASSIGNED, actor, updated, Map.of("assignee", updated.assignee()));
        publish(IncidentEventType.INCIDENT_ASSIGNED, updated, null, actor, now);
        return updated;
    }

    public Incident addNote(UUID incidentId, String text, String actor) {
        Instant now = clock.instant();
        Incident updated = repository.save(load(incidentId).addNote(text, actor, now));
        audit(AuditEventType.INCIDENT_NOTE_ADDED, actor, updated, Map.of());
        publish(IncidentEventType.INCIDENT_NOTE_ADDED, updated, null, actor, now);
        return updated;
    }

    public Incident addEvidence(UUID incidentId, EvidenceType type, String reference, String description,
                                String actor) {
        Instant now = clock.instant();
        Incident updated = repository.save(load(incidentId).addEvidence(type, reference, description, actor, now));
        audit(AuditEventType.INCIDENT_EVIDENCE_ADDED, actor, updated, Map.of("evidenceType", type.name()));
        publish(IncidentEventType.INCIDENT_EVIDENCE_ADDED, updated, null, actor, now);
        return updated;
    }

    /** Playbooks recomendados para as regras do incidente (RF-15). */
    public List<RecommendedPlaybook> recommendations(UUID incidentId) {
        Incident incident = load(incidentId);
        List<String> hinted = incident.recommendedPlaybookId() == null
                ? List.of() : List.of(incident.recommendedPlaybookId());
        return playbooks.recommend(incident.ruleIds(), hinted);
    }

    /**
     * Executa um passo de playbook de forma SIMULADA: nada real acontece; o
     * resultado e registrado na linha do tempo, na auditoria e no topico de
     * incidentes.
     */
    public Incident executePlaybookStep(UUID incidentId, String playbookId, String stepId, String actor) {
        Incident current = load(incidentId);
        SimulatedPlaybookStep result = playbooks.simulate(playbookId, stepId);
        Instant now = clock.instant();
        PlaybookExecution execution = new PlaybookExecution(UUID.randomUUID(), result.playbookId(), result.stepId(),
                result.stepTitle(), result.phase(), result.actionType(), result.automated(), true, result.outcome(),
                actor, now);
        Incident updated = repository.save(current.recordPlaybookExecution(execution, now));
        audit(AuditEventType.PLAYBOOK_STEP_EXECUTED, actor, updated, Map.of(
                "playbookId", result.playbookId(),
                "stepId", result.stepId(),
                "actionType", result.actionType(),
                "simulated", "true"));
        publish(IncidentEventType.PLAYBOOK_STEP_EXECUTED, updated, null, actor, now);
        return updated;
    }

    private Incident load(UUID incidentId) {
        return repository.findById(incidentId).orElseThrow(() -> new IncidentNotFoundException(incidentId));
    }

    private static List<String> hints(List<AlertSnapshot> snapshots) {
        return snapshots.stream().map(AlertSnapshot::recommendedPlaybookId).filter(Objects::nonNull).toList();
    }

    private void audit(AuditEventType type, String actor, Incident incident, Map<String, String> extra) {
        Map<String, String> details = new HashMap<>(extra);
        details.put("incidentId", incident.incidentId().toString());
        auditPort.record(AuditEvent.of(type, actor, details));
    }

    private void publish(IncidentEventType type, Incident incident, IncidentStatus previousStatus, String actor,
                         Instant now) {
        publisher.publish(new IncidentEvent(UUID.randomUUID(), type, incident, previousStatus, actor, now));
    }
}
