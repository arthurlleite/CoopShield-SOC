package com.coopshield.soc.incident.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.coopshield.soc.incident.domain.IncidentFixtures.T0;
import static org.assertj.core.api.Assertions.assertThat;

class SocMetricsCalculatorTest {

    private static final Instant NOW = T0.plusSeconds(86_400);

    private final SocMetricsCalculator calculator = new SocMetricsCalculator();

    private static AlertSnapshot alert(IncidentSeverity severity, LinkedAlertStatus status, long detectionDelay,
                                       Long acknowledgeDelay) {
        Instant created = T0.plusSeconds(detectionDelay);
        return new AlertSnapshot(UUID.randomUUID(), "RULE-001", "Regra", "synthetic-user-01", "corr", severity,
                status, 50, List.of(), null, T0, created,
                acknowledgeDelay == null ? null : created.plusSeconds(acknowledgeDelay), null);
    }

    private static Incident incident(IncidentSeverity severity, boolean closedAfterSeconds, long seconds) {
        Incident incident = Incident.open(UUID.randomUUID(), "Incidente", List.of(
                        IncidentFixtures.snapshot("RULE-001", severity)), null, null, "ana", T0)
                .transitionTo(IncidentStatus.INVESTIGATING, "ana", null, null, null, T0.plusSeconds(1));
        if (closedAfterSeconds) {
            return incident.transitionTo(IncidentStatus.CLOSED, "ana", null, IncidentClassification.FALSE_POSITIVE,
                    "Benigno", T0.plusSeconds(seconds));
        }
        return incident;
    }

    @Test
    void countsActiveAlertsAndOpenIncidentsWithAllKeysInStableOrder() {
        List<AlertSnapshot> alerts = List.of(
                alert(IncidentSeverity.HIGH, LinkedAlertStatus.NEW, 2, null),
                alert(IncidentSeverity.CRITICAL, LinkedAlertStatus.ACKNOWLEDGED, 4, 60L),
                alert(IncidentSeverity.HIGH, LinkedAlertStatus.IN_TRIAGE, 6, 120L),
                alert(IncidentSeverity.LOW, LinkedAlertStatus.RESOLVED, 8, 30L),
                alert(IncidentSeverity.MEDIUM, LinkedAlertStatus.ESCALATED, 10, 90L));
        List<Incident> incidents = List.of(
                incident(IncidentSeverity.CRITICAL, false, 0),
                incident(IncidentSeverity.HIGH, false, 0),
                incident(IncidentSeverity.MEDIUM, true, 3600));

        SocMetrics metrics = calculator.calculate(alerts, incidents, NOW);

        assertThat(metrics.generatedAt()).isEqualTo(NOW);
        assertThat(metrics.activeAlerts()).isEqualTo(3);
        assertThat(metrics.activeAlertsByStatus()).containsExactly(
                entry("NEW", 1L), entry("ACKNOWLEDGED", 1L), entry("IN_TRIAGE", 1L));
        assertThat(metrics.activeAlertsBySeverity()).containsExactly(
                entry("LOW", 0L), entry("MEDIUM", 0L), entry("HIGH", 2L), entry("CRITICAL", 1L));
        assertThat(metrics.alertsByStatus()).containsExactly(entry("NEW", 1L), entry("ACKNOWLEDGED", 1L),
                entry("IN_TRIAGE", 1L), entry("ESCALATED", 1L), entry("RESOLVED", 1L), entry("FALSE_POSITIVE", 0L));
        assertThat(metrics.openIncidents()).isEqualTo(2);
        assertThat(metrics.openIncidentsBySeverity()).containsExactly(
                entry("LOW", 0L), entry("MEDIUM", 0L), entry("HIGH", 1L), entry("CRITICAL", 1L));
        assertThat(metrics.incidentsByStatus()).containsEntry("INVESTIGATING", 2L).containsEntry("CLOSED", 1L)
                .containsEntry("OPEN", 0L).hasSize(6);
        assertThat(metrics.criticalOpenIncidents()).isEqualTo(1);

        // MTTD: 2,4,6,8,10 s -> media 6, mediana 6
        assertThat(metrics.mttd()).isEqualTo(new TimeMetric(6L, 6L, 5));
        // MTTA: 60,120,30,90 -> media 75, mediana (60+90)/2 = 75
        assertThat(metrics.mtta()).isEqualTo(new TimeMetric(75L, 75L, 4));
        // MTTR: apenas o incidente encerrado (3600 s)
        assertThat(metrics.mttr()).isEqualTo(new TimeMetric(3600L, 3600L, 1));
    }

    @Test
    void emptyDataProducesZerosAndNullTimes() {
        SocMetrics metrics = calculator.calculate(List.of(), List.of(), NOW);

        assertThat(metrics.activeAlerts()).isZero();
        assertThat(metrics.openIncidents()).isZero();
        assertThat(metrics.activeAlertsBySeverity()).containsOnlyKeys("LOW", "MEDIUM", "HIGH", "CRITICAL");
        assertThat(metrics.mttd()).isEqualTo(new TimeMetric(null, null, 0));
        assertThat(metrics.mtta().averageSeconds()).isNull();
        assertThat(metrics.mttr().sampleSize()).isZero();
    }

    @Test
    void aggregationTruncatesAndClampsNegativeIntervals() {
        TimeMetric metric = SocMetricsCalculator.aggregate(List.of(
                Duration.ofSeconds(-5), Duration.ofSeconds(1), Duration.ofSeconds(2)));

        assertThat(metric).isEqualTo(new TimeMetric(1L, 1L, 3)); // (0+1+2)/3 = 1
        assertThat(SocMetricsCalculator.aggregate(List.of(Duration.ofSeconds(1), Duration.ofSeconds(2))))
                .isEqualTo(new TimeMetric(1L, 1L, 2)); // 1.5 truncado
    }

    @Test
    void calculationIsDeterministic() {
        List<AlertSnapshot> alerts = List.of(alert(IncidentSeverity.HIGH, LinkedAlertStatus.NEW, 3, null));
        assertThat(calculator.calculate(alerts, List.of(), NOW)).isEqualTo(calculator.calculate(alerts, List.of(), NOW));
    }

    private static java.util.Map.Entry<String, Long> entry(String key, Long value) {
        return java.util.Map.entry(key, value);
    }
}
