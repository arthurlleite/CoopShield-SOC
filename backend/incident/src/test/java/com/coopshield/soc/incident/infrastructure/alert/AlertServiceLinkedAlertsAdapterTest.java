package com.coopshield.soc.incident.infrastructure.alert;

import com.coopshield.soc.alert.application.AlertNotFoundException;
import com.coopshield.soc.alert.application.AlertService;
import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertCandidate;
import com.coopshield.soc.alert.domain.AlertRiskFactor;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.alert.domain.AlertStatus;
import com.coopshield.soc.alert.domain.IllegalAlertTransitionException;
import com.coopshield.soc.alert.domain.InvalidAlertCommandException;
import com.coopshield.soc.incident.application.AlertNotPromotableException;
import com.coopshield.soc.incident.application.LinkedAlertNotFoundException;
import com.coopshield.soc.incident.domain.AlertSnapshot;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.InvalidIncidentCommandException;
import com.coopshield.soc.incident.domain.LinkedAlertStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AlertServiceLinkedAlertsAdapterTest {

    private final AlertService alertService = mock(AlertService.class);
    private final AlertServiceLinkedAlertsAdapter adapter = new AlertServiceLinkedAlertsAdapter(alertService);

    @ParameterizedTest
    @EnumSource(AlertStatus.class)
    void everyAlertStatusHasAMirrorWithTheSameActiveSemantics(AlertStatus status) {
        LinkedAlertStatus mirror = LinkedAlertStatus.valueOf(status.name());
        assertThat(mirror.active()).isEqualTo(status.active());
    }

    @ParameterizedTest
    @EnumSource(AlertSeverity.class)
    void everyAlertSeverityHasAnIncidentSeverity(AlertSeverity severity) {
        assertThat(IncidentSeverity.valueOf(severity.name()).ordinal()).isEqualTo(severity.ordinal());
    }

    @Test
    void mapsAlertToSnapshot() {
        Alert alert = Alert.create(new AlertCandidate(UUID.randomUUID(), UUID.randomUUID(), "RULE-008", "Exportacao",
                "synthetic-user-02", "corr", AlertSeverity.HIGH, "Exfiltration", "T1567", "playbook-exportacao-anormal",
                75, List.of(new AlertRiskFactor("SEVERITY", 45, "HIGH")), List.of("evt-1"),
                Instant.parse("2026-08-24T10:00:00Z")), UUID.randomUUID(), Instant.parse("2026-08-24T10:00:03Z"));
        when(alertService.findAll()).thenReturn(List.of(alert));

        AlertSnapshot snapshot = adapter.findAll().get(0);

        assertThat(snapshot.alertId()).isEqualTo(alert.alertId());
        assertThat(snapshot.severity()).isEqualTo(IncidentSeverity.HIGH);
        assertThat(snapshot.status()).isEqualTo(LinkedAlertStatus.NEW);
        assertThat(snapshot.evidenceEventIds()).containsExactly("evt-1");
        assertThat(snapshot.recommendedPlaybookId()).isEqualTo("playbook-exportacao-anormal");
        assertThat(snapshot.detectedAt()).isEqualTo(alert.detectedAt());
    }

    @Test
    void translatesAlertExceptions() {
        UUID missing = UUID.randomUUID();
        when(alertService.loadForEscalation(anyList())).thenThrow(new AlertNotFoundException(missing));
        assertThatThrownBy(() -> adapter.loadForEscalation(List.of(missing)))
                .isInstanceOf(LinkedAlertNotFoundException.class).hasMessageContaining(missing.toString());

        when(alertService.escalate(anyList(), any(), any()))
                .thenThrow(new IllegalAlertTransitionException("not promotable"));
        assertThatThrownBy(() -> adapter.escalate(List.of(missing), UUID.randomUUID(), "ana"))
                .isInstanceOf(AlertNotPromotableException.class);

        when(alertService.resolveEscalated(anyList(), any(), any()))
                .thenThrow(new InvalidAlertCommandException("invalid"));
        assertThatThrownBy(() -> adapter.resolve(List.of(missing), UUID.randomUUID(), "ana"))
                .isInstanceOf(InvalidIncidentCommandException.class);
    }
}
