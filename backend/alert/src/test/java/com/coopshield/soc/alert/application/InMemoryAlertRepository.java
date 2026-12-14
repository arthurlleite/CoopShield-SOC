package com.coopshield.soc.alert.application;

import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.alert.domain.AlertStatus;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Fake em memoria de {@link AlertRepository} com a mesma semantica do
 * adaptador MongoDB: unicidade por {@code matchId} e versao otimista.
 */
public class InMemoryAlertRepository implements AlertRepository {

    private final Map<UUID, Alert> alerts = new LinkedHashMap<>();

    @Override
    public synchronized boolean insertIfAbsent(Alert alert) {
        boolean duplicate = alerts.containsKey(alert.alertId())
                || alerts.values().stream().anyMatch(existing -> existing.matchId().equals(alert.matchId()));
        if (duplicate) {
            return false;
        }
        alerts.put(alert.alertId(), withVersion(alert, 0L));
        return true;
    }

    @Override
    public synchronized Alert save(Alert alert) {
        Alert stored = alerts.get(alert.alertId());
        if (stored != null && !Objects.equals(stored.version(), alert.version())) {
            throw new ConcurrentAlertUpdateException("stale version", null);
        }
        Alert saved = withVersion(alert, stored == null ? 0L : stored.version() + 1);
        alerts.put(alert.alertId(), saved);
        return saved;
    }

    @Override
    public synchronized Optional<Alert> findById(UUID alertId) {
        return Optional.ofNullable(alerts.get(alertId));
    }

    @Override
    public synchronized Optional<Alert> findByMatchId(UUID matchId) {
        return alerts.values().stream().filter(alert -> alert.matchId().equals(matchId)).findFirst();
    }

    @Override
    public synchronized List<Alert> findByIds(Collection<UUID> alertIds) {
        return alertIds.stream().distinct().map(alerts::get).filter(Objects::nonNull).toList();
    }

    @Override
    public synchronized List<Alert> search(AlertStatus status, AlertSeverity severity, int limit) {
        return alerts.values().stream()
                .filter(alert -> status == null || alert.status() == status)
                .filter(alert -> severity == null || alert.severity() == severity)
                .sorted(Comparator.comparing(Alert::createdAt).reversed())
                .limit(limit)
                .toList();
    }

    @Override
    public synchronized List<Alert> findAll() {
        return List.copyOf(alerts.values());
    }

    public synchronized int size() {
        return alerts.size();
    }

    private static Alert withVersion(Alert a, Long version) {
        return new Alert(a.alertId(), a.assessmentId(), a.matchId(), a.ruleId(), a.ruleName(), a.actorUserId(),
                a.correlationId(), a.severity(), a.priority(), a.status(), a.mitreTactic(), a.mitreTechnique(),
                a.riskScore(), a.riskFactors(), a.evidenceEventIds(), a.recommendedPlaybookId(), a.assignee(),
                a.incidentId(), a.detectedAt(), a.createdAt(), a.acknowledgedAt(), a.resolvedAt(), a.updatedAt(),
                a.history(), version);
    }
}
