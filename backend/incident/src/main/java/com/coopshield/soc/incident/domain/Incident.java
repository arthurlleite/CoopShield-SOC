package com.coopshield.soc.incident.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Incidente de seguranca (RF-12, RF-13): um ou mais alertas promovidos, com
 * linha do tempo automatica e notas do analista, evidencias, playbook
 * recomendado e execucoes simuladas de passos de playbook. Imutavel: cada
 * operacao retorna uma nova instancia e acrescenta uma entrada a linha do
 * tempo. {@code version} e o controle de concorrencia otimista da
 * persistencia (nulo antes do primeiro armazenamento).
 *
 * <p>Opcionais (podem ser nulos): {@code classification},
 * {@code resolutionSummary}, {@code assignee}, {@code recommendedPlaybookId},
 * {@code containedAt}, {@code closedAt}, {@code version}.
 */
public record Incident(
        UUID incidentId,
        String title,
        IncidentSeverity severity,
        IncidentStatus status,
        IncidentClassification classification,
        String resolutionSummary,
        List<UUID> alertIds,
        List<String> ruleIds,
        List<String> affectedUserIds,
        List<String> correlationIds,
        String assignee,
        String recommendedPlaybookId,
        List<Evidence> evidence,
        List<TimelineEntry> timeline,
        List<PlaybookExecution> playbookExecutions,
        String createdBy,
        Instant createdAt,
        Instant updatedAt,
        Instant containedAt,
        Instant closedAt,
        Long version
) {

    public static final int MAX_TITLE_LENGTH = 200;

    public Incident {
        Objects.requireNonNull(incidentId, "incidentId must not be null");
        Objects.requireNonNull(title, "title must not be null");
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(alertIds, "alertIds must not be null");
        Objects.requireNonNull(ruleIds, "ruleIds must not be null");
        Objects.requireNonNull(affectedUserIds, "affectedUserIds must not be null");
        Objects.requireNonNull(correlationIds, "correlationIds must not be null");
        Objects.requireNonNull(evidence, "evidence must not be null");
        Objects.requireNonNull(timeline, "timeline must not be null");
        Objects.requireNonNull(playbookExecutions, "playbookExecutions must not be null");
        Objects.requireNonNull(createdBy, "createdBy must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        if (title.isBlank() || title.length() > MAX_TITLE_LENGTH) {
            throw new InvalidIncidentCommandException("title must have 1 to " + MAX_TITLE_LENGTH + " characters");
        }
        if (alertIds.isEmpty()) {
            throw new InvalidIncidentCommandException("an incident requires at least one alert");
        }
        alertIds = List.copyOf(alertIds);
        ruleIds = List.copyOf(ruleIds);
        affectedUserIds = List.copyOf(affectedUserIds);
        correlationIds = List.copyOf(correlationIds);
        evidence = List.copyOf(evidence);
        timeline = List.copyOf(timeline);
        playbookExecutions = List.copyOf(playbookExecutions);
    }

    /**
     * Abre um incidente a partir de alertas ja validados para promocao.
     * Severidade = maior severidade entre os alertas; cada alerta e cada
     * evento de evidencia viram uma {@link Evidence}. Sem titulo informado,
     * usa o nome da regra do alerta mais severo (desempate pela maior
     * pontuacao de risco).
     */
    public static Incident open(UUID incidentId, String requestedTitle, List<AlertSnapshot> alerts,
                                String recommendedPlaybookId, String assignee, String actor, Instant now) {
        if (alerts.isEmpty()) {
            throw new InvalidIncidentCommandException("an incident requires at least one alert");
        }
        AlertSnapshot leading = alerts.stream()
                .max(Comparator.comparing(AlertSnapshot::severity).thenComparingInt(AlertSnapshot::riskScore))
                .orElseThrow();
        String title = requestedTitle == null || requestedTitle.isBlank()
                ? truncate("Incidente: " + leading.ruleName())
                : requestedTitle.strip();
        List<Evidence> evidence = new ArrayList<>();
        for (AlertSnapshot alert : alerts) {
            evidence.add(new Evidence(UUID.randomUUID(), EvidenceType.ALERT, alert.alertId().toString(),
                    "Alerta " + alert.ruleId() + " - " + alert.ruleName() + " (risco " + alert.riskScore() + ")",
                    actor, now));
            for (String eventId : alert.evidenceEventIds()) {
                evidence.add(new Evidence(UUID.randomUUID(), EvidenceType.SECURITY_EVENT, eventId,
                        "Evento que acionou " + alert.ruleId(), actor, now));
            }
        }
        List<TimelineEntry> timeline = new ArrayList<>();
        timeline.add(TimelineEntry.of(TimelineEntryType.CREATED, actor, now,
                "Incidente aberto a partir de " + alerts.size() + " alerta(s): "
                        + String.join(", ", alerts.stream().map(a -> a.alertId().toString()).toList())
                        + (recommendedPlaybookId == null ? "" : ". Playbook recomendado: " + recommendedPlaybookId)));
        String normalizedAssignee = assignee == null || assignee.isBlank() ? null : assignee.strip();
        if (normalizedAssignee != null) {
            timeline.add(TimelineEntry.of(TimelineEntryType.ASSIGNED, actor, now,
                    "Responsavel definido: " + normalizedAssignee));
        }
        return new Incident(incidentId, title,
                IncidentSeverity.max(alerts.stream().map(AlertSnapshot::severity).toList()), IncidentStatus.OPEN,
                null, null, alerts.stream().map(AlertSnapshot::alertId).toList(),
                alerts.stream().map(AlertSnapshot::ruleId).distinct().sorted().toList(),
                alerts.stream().map(AlertSnapshot::actorUserId).distinct().sorted().toList(),
                alerts.stream().map(AlertSnapshot::correlationId).distinct().sorted().toList(),
                normalizedAssignee, recommendedPlaybookId, evidence, timeline, List.of(), actor, now, now, null, null,
                null);
    }

    /**
     * Aplica uma transicao do ciclo de vida. Encerramento exige
     * classificacao e resumo de resolucao; verdadeiro positivo so encerra a
     * partir de RECOVERED, e falso positivo/benigno so a partir de
     * INVESTIGATING (ver {@link IncidentClassification}).
     */
    public Incident transitionTo(IncidentStatus target, String actor, String reason,
                                 IncidentClassification closingClassification, String closingSummary, Instant at) {
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(at, "at must not be null");
        if (!status.canTransitionTo(target)) {
            throw IllegalIncidentTransitionException.of(status, target);
        }
        IncidentClassification newClassification = classification;
        String newSummary = resolutionSummary;
        Instant newClosedAt = closedAt;
        if (target == IncidentStatus.CLOSED) {
            validateClosure(closingClassification, closingSummary);
            newClassification = closingClassification;
            newSummary = closingSummary.strip();
            newClosedAt = at;
        }
        Instant newContainedAt = target == IncidentStatus.CONTAINED ? at : containedAt;
        String normalizedReason = reason == null || reason.isBlank() ? null : reason.strip();
        String message = "Status alterado de " + status + " para " + target
                + (normalizedReason == null ? "" : ". Motivo: " + normalizedReason)
                + (target == IncidentStatus.CLOSED ? ". Classificacao: " + newClassification : "");
        List<TimelineEntry> newTimeline = append(TimelineEntry.of(TimelineEntryType.STATUS_CHANGED, actor, at, message));
        return new Incident(incidentId, title, severity, target, newClassification, newSummary, alertIds, ruleIds,
                affectedUserIds, correlationIds, assignee, recommendedPlaybookId, evidence, newTimeline,
                playbookExecutions, createdBy, createdAt, at, newContainedAt, newClosedAt, version);
    }

    public Incident assignTo(String newAssignee, String actor, Instant at) {
        requireOpen("reassign");
        if (newAssignee == null || newAssignee.isBlank()) {
            throw new InvalidIncidentCommandException("assignee must not be blank");
        }
        String normalized = newAssignee.strip();
        List<TimelineEntry> newTimeline = append(TimelineEntry.of(TimelineEntryType.ASSIGNED, actor, at,
                "Responsavel definido: " + normalized));
        return new Incident(incidentId, title, severity, status, classification, resolutionSummary, alertIds, ruleIds,
                affectedUserIds, correlationIds, normalized, recommendedPlaybookId, evidence, newTimeline,
                playbookExecutions, createdBy, createdAt, at, containedAt, closedAt, version);
    }

    /**
     * Nota do analista (RF-13). Permitida em qualquer estado, inclusive
     * CLOSED, para registro de licoes aprendidas (pos-incidente).
     */
    public Incident addNote(String text, String actor, Instant at) {
        if (text == null || text.isBlank()) {
            throw new InvalidIncidentCommandException("note must not be blank");
        }
        List<TimelineEntry> newTimeline = append(TimelineEntry.of(TimelineEntryType.NOTE, actor, at, text.strip()));
        return new Incident(incidentId, title, severity, status, classification, resolutionSummary, alertIds, ruleIds,
                affectedUserIds, correlationIds, assignee, recommendedPlaybookId, evidence, newTimeline,
                playbookExecutions, createdBy, createdAt, at, containedAt, closedAt, version);
    }

    public Incident addEvidence(EvidenceType type, String reference, String description, String actor, Instant at) {
        requireOpen("add evidence to");
        Objects.requireNonNull(type, "type must not be null");
        if (type == EvidenceType.ALERT) {
            throw new InvalidIncidentCommandException("alert evidence is added only by promotion");
        }
        if (reference == null || reference.isBlank() || description == null || description.isBlank()) {
            throw new InvalidIncidentCommandException("evidence reference and description must not be blank");
        }
        Evidence item = new Evidence(UUID.randomUUID(), type, reference.strip(), description.strip(), actor, at);
        List<Evidence> newEvidence = new ArrayList<>(evidence);
        newEvidence.add(item);
        List<TimelineEntry> newTimeline = append(TimelineEntry.of(TimelineEntryType.EVIDENCE_ADDED, actor, at,
                "Evidencia adicionada (" + type + "): " + item.reference()));
        return new Incident(incidentId, title, severity, status, classification, resolutionSummary, alertIds, ruleIds,
                affectedUserIds, correlationIds, assignee, recommendedPlaybookId, newEvidence, newTimeline,
                playbookExecutions, createdBy, createdAt, at, containedAt, closedAt, version);
    }

    /**
     * Registra a execucao simulada de um passo de playbook. So e aceita
     * enquanto o incidente esta em tratamento ativo (INVESTIGATING ate
     * RECOVERED) e cada passo e executado no maximo uma vez por incidente.
     */
    public Incident recordPlaybookExecution(PlaybookExecution execution, Instant at) {
        Objects.requireNonNull(execution, "execution must not be null");
        if (!status.acceptsResponseActions()) {
            throw new IllegalIncidentTransitionException(
                    "Playbook steps cannot be executed while the incident is " + status);
        }
        if (hasExecuted(execution.playbookId(), execution.stepId())) {
            throw new IllegalIncidentTransitionException("Step " + execution.playbookId() + "/" + execution.stepId()
                    + " was already executed for this incident");
        }
        List<PlaybookExecution> newExecutions = new ArrayList<>(playbookExecutions);
        newExecutions.add(execution);
        List<TimelineEntry> newTimeline = append(TimelineEntry.of(TimelineEntryType.PLAYBOOK_STEP_EXECUTED,
                execution.executedBy(), at, execution.playbookId() + " / " + execution.stepTitle() + ": "
                        + execution.outcome()));
        return new Incident(incidentId, title, severity, status, classification, resolutionSummary, alertIds, ruleIds,
                affectedUserIds, correlationIds, assignee, recommendedPlaybookId, evidence, newTimeline, newExecutions,
                createdBy, createdAt, at, containedAt, closedAt, version);
    }

    public boolean hasExecuted(String playbookId, String stepId) {
        return playbookExecutions.stream()
                .anyMatch(e -> e.playbookId().equals(playbookId) && e.stepId().equals(stepId));
    }

    private void validateClosure(IncidentClassification closingClassification, String closingSummary) {
        if (closingClassification == null) {
            throw new InvalidIncidentCommandException("classification is required to close an incident");
        }
        if (closingSummary == null || closingSummary.isBlank()) {
            throw new InvalidIncidentCommandException("resolutionSummary is required to close an incident");
        }
        if (status == IncidentStatus.INVESTIGATING && closingClassification == IncidentClassification.TRUE_POSITIVE) {
            throw new IllegalIncidentTransitionException(
                    "A true positive must go through containment, eradication and recovery before closing");
        }
        if (status == IncidentStatus.RECOVERED && closingClassification != IncidentClassification.TRUE_POSITIVE) {
            throw new IllegalIncidentTransitionException(
                    "An incident that was contained and recovered must be closed as TRUE_POSITIVE");
        }
    }

    private void requireOpen(String action) {
        if (!status.open()) {
            throw new IllegalIncidentTransitionException("Cannot " + action + " a closed incident");
        }
    }

    private List<TimelineEntry> append(TimelineEntry entry) {
        List<TimelineEntry> newTimeline = new ArrayList<>(timeline);
        newTimeline.add(entry);
        return newTimeline;
    }

    private static String truncate(String value) {
        return value.length() <= MAX_TITLE_LENGTH ? value : value.substring(0, MAX_TITLE_LENGTH);
    }
}
