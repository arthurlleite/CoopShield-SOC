package com.coopshield.soc.incident.infrastructure.alert;

import com.coopshield.soc.alert.application.AlertNotFoundException;
import com.coopshield.soc.alert.application.AlertService;
import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.IllegalAlertTransitionException;
import com.coopshield.soc.alert.domain.InvalidAlertCommandException;
import com.coopshield.soc.incident.application.AlertNotPromotableException;
import com.coopshield.soc.incident.application.LinkedAlertNotFoundException;
import com.coopshield.soc.incident.application.LinkedAlertsPort;
import com.coopshield.soc.incident.domain.AlertSnapshot;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.InvalidIncidentCommandException;
import com.coopshield.soc.incident.domain.LinkedAlertStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Unico ponto de {@code incident} que conhece o modulo {@code alert}:
 * adapta {@link AlertService} a porta {@link LinkedAlertsPort} e traduz as
 * excecoes de alerta para as de incidente. A dependencia e de mao unica
 * (incident -&gt; alert), sem ciclo de compilacao.
 */
@Component
public class AlertServiceLinkedAlertsAdapter implements LinkedAlertsPort {

    private final AlertService alertService;

    public AlertServiceLinkedAlertsAdapter(AlertService alertService) {
        this.alertService = alertService;
    }

    @Override
    public List<AlertSnapshot> loadForEscalation(List<UUID> alertIds) {
        return translated(() -> alertService.loadForEscalation(alertIds).stream()
                .map(AlertServiceLinkedAlertsAdapter::toSnapshot).toList());
    }

    @Override
    public void escalate(List<UUID> alertIds, UUID incidentId, String actor) {
        translated(() -> alertService.escalate(alertIds, incidentId, actor));
    }

    @Override
    public void resolve(List<UUID> alertIds, UUID incidentId, String actor) {
        translated(() -> alertService.resolveEscalated(alertIds, incidentId, actor));
    }

    @Override
    public List<AlertSnapshot> findAll() {
        return alertService.findAll().stream().map(AlertServiceLinkedAlertsAdapter::toSnapshot).toList();
    }

    static AlertSnapshot toSnapshot(Alert alert) {
        return new AlertSnapshot(alert.alertId(), alert.ruleId(), alert.ruleName(), alert.actorUserId(),
                alert.correlationId(), IncidentSeverity.valueOf(alert.severity().name()),
                LinkedAlertStatus.valueOf(alert.status().name()), alert.riskScore(), alert.evidenceEventIds(),
                alert.recommendedPlaybookId(), alert.detectedAt(), alert.createdAt(), alert.acknowledgedAt(),
                alert.resolvedAt());
    }

    private static <T> T translated(Supplier<T> call) {
        try {
            return call.get();
        } catch (AlertNotFoundException e) {
            throw new LinkedAlertNotFoundException(e.alertId());
        } catch (IllegalAlertTransitionException e) {
            throw new AlertNotPromotableException(e.getMessage());
        } catch (InvalidAlertCommandException e) {
            throw new InvalidIncidentCommandException(e.getMessage());
        }
    }
}
