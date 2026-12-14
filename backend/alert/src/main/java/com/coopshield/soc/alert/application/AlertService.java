package com.coopshield.soc.alert.application;

import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertCandidate;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.alert.domain.AlertStatus;
import com.coopshield.soc.alert.domain.IllegalAlertTransitionException;
import com.coopshield.soc.alert.domain.InvalidAlertCommandException;
import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.audit.domain.AuditEventType;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Casos de uso do ciclo de vida de alertas: criacao idempotente a partir de
 * {@code security.risk-scores}, transicoes manuais, atribuicao e os dois
 * pontos de integracao com {@code incident} (promocao e resolucao pelo
 * encerramento do incidente). Toda mudanca feita por uma pessoa e auditada
 * (RF-19) apenas com identificadores e estados - nunca com o texto da
 * justificativa, que fica no historico do proprio alerta.
 */
public class AlertService {

    public static final int MAX_SEARCH_LIMIT = 500;

    private final AlertRepository repository;
    private final AuditPort auditPort;
    private final Clock clock;

    public AlertService(AlertRepository repository, AuditPort auditPort, Clock clock) {
        this.repository = repository;
        this.auditPort = auditPort;
        this.clock = clock;
    }

    /**
     * Cria o alerta de uma pontuacao de risco. Entregas duplicadas da mesma
     * correspondencia ({@code matchId}) retornam o alerta ja existente sem
     * criar outro (RNF-11), inclusive sob corrida entre consumidores.
     */
    public Alert ingest(AlertCandidate candidate) {
        Optional<Alert> existing = repository.findByMatchId(candidate.matchId());
        if (existing.isPresent()) {
            return existing.get();
        }
        Alert alert = Alert.create(candidate, UUID.randomUUID(), clock.instant());
        if (repository.insertIfAbsent(alert)) {
            return alert;
        }
        return repository.findByMatchId(candidate.matchId()).orElseThrow(() -> new IllegalStateException(
                "Alert for match " + candidate.matchId() + " reported as duplicate but not found"));
    }

    public Optional<Alert> find(UUID alertId) {
        return repository.findById(alertId);
    }

    public List<Alert> search(AlertStatus status, AlertSeverity severity, int limit) {
        return repository.search(status, severity, Math.max(1, Math.min(MAX_SEARCH_LIMIT, limit)));
    }

    public List<Alert> findAll() {
        return repository.findAll();
    }

    /** Transicao manual (API): nao permite entrar nem sair de ESCALATED. */
    public Alert transition(UUID alertId, AlertStatus target, String reason, String actor) {
        Alert current = load(alertId);
        if (!current.status().canTransitionManuallyTo(target)) {
            throw IllegalAlertTransitionException.of(current.status(), target);
        }
        Alert updated = repository.save(current.transitionTo(target, actor, reason, clock.instant()));
        auditStatusChange(updated, current.status(), actor);
        return updated;
    }

    public Alert assign(UUID alertId, String assignee, String actor) {
        if (assignee == null || assignee.isBlank()) {
            throw new InvalidAlertCommandException("assignee must not be blank");
        }
        Alert current = load(alertId);
        Alert updated = repository.save(current.assignTo(assignee.strip(), clock.instant()));
        auditPort.record(AuditEvent.of(AuditEventType.ALERT_ASSIGNED, actor, Map.of(
                "alertId", updated.alertId().toString(),
                "assignee", updated.assignee())));
        return updated;
    }

    /**
     * Carrega e valida os alertas a promover, sem altera-los: todos devem
     * existir e poder ir para ESCALATED. Usado pelo incidente antes de se
     * criar, para que uma lista invalida nao deixe nenhum efeito parcial.
     */
    public List<Alert> loadForEscalation(List<UUID> alertIds) {
        List<UUID> distinctIds = List.copyOf(new LinkedHashSet<>(alertIds));
        if (distinctIds.isEmpty()) {
            throw new InvalidAlertCommandException("At least one alert is required");
        }
        Map<UUID, Alert> found = repository.findByIds(distinctIds).stream()
                .collect(Collectors.toMap(Alert::alertId, Function.identity()));
        List<Alert> alerts = new ArrayList<>();
        for (UUID alertId : distinctIds) {
            Alert alert = found.get(alertId);
            if (alert == null) {
                throw new AlertNotFoundException(alertId);
            }
            if (!alert.status().canTransitionTo(AlertStatus.ESCALATED)) {
                throw new IllegalAlertTransitionException("Alert " + alertId + " in status " + alert.status()
                        + " cannot be promoted to an incident");
            }
            alerts.add(alert);
        }
        return List.copyOf(alerts);
    }

    /** Promove os alertas ao incidente informado (RF-12). */
    public List<Alert> escalate(List<UUID> alertIds, UUID incidentId, String actor) {
        List<Alert> escalated = new ArrayList<>();
        Instant now = clock.instant();
        for (Alert alert : loadForEscalation(alertIds)) {
            Alert updated = repository.save(alert.escalate(incidentId, actor, now));
            auditStatusChange(updated, alert.status(), actor);
            escalated.add(updated);
        }
        return List.copyOf(escalated);
    }

    /**
     * Resolve os alertas ainda ESCALATED para o incidente encerrado. Alertas
     * que ja nao estejam vinculados a ele sao ignorados.
     */
    public List<Alert> resolveEscalated(List<UUID> alertIds, UUID incidentId, String actor) {
        List<Alert> resolved = new ArrayList<>();
        Instant now = clock.instant();
        for (Alert alert : repository.findByIds(alertIds)) {
            if (alert.status() == AlertStatus.ESCALATED && incidentId.equals(alert.incidentId())) {
                Alert updated = repository.save(alert.resolveByIncident(incidentId, actor, now));
                auditStatusChange(updated, alert.status(), actor);
                resolved.add(updated);
            }
        }
        return List.copyOf(resolved);
    }

    private Alert load(UUID alertId) {
        return repository.findById(alertId).orElseThrow(() -> new AlertNotFoundException(alertId));
    }

    private void auditStatusChange(Alert alert, AlertStatus from, String actor) {
        auditPort.record(AuditEvent.of(AuditEventType.ALERT_STATUS_CHANGED, actor, Map.of(
                "alertId", alert.alertId().toString(),
                "ruleId", alert.ruleId(),
                "fromStatus", from.name(),
                "toStatus", alert.status().name())));
    }
}
