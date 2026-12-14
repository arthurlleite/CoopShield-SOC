package com.coopshield.soc.incident.infrastructure.web;

import com.coopshield.soc.incident.domain.SocMetrics;
import com.coopshield.soc.incident.domain.TimeMetric;

import java.time.Instant;
import java.util.Map;

/** Metricas do dashboard do SOC (RF-16); tempos em segundos. */
public record SocMetricsResponse(
        Instant generatedAt,
        long activeAlerts,
        Map<String, Long> activeAlertsByStatus,
        Map<String, Long> activeAlertsBySeverity,
        Map<String, Long> alertsByStatus,
        long openIncidents,
        Map<String, Long> openIncidentsBySeverity,
        Map<String, Long> incidentsByStatus,
        long criticalOpenIncidents,
        TimeMetricResponse mttd,
        TimeMetricResponse mtta,
        TimeMetricResponse mttr
) {

    public static SocMetricsResponse from(SocMetrics m) {
        return new SocMetricsResponse(m.generatedAt(), m.activeAlerts(), m.activeAlertsByStatus(),
                m.activeAlertsBySeverity(), m.alertsByStatus(), m.openIncidents(), m.openIncidentsBySeverity(),
                m.incidentsByStatus(), m.criticalOpenIncidents(), TimeMetricResponse.from(m.mttd()),
                TimeMetricResponse.from(m.mtta()), TimeMetricResponse.from(m.mttr()));
    }

    public record TimeMetricResponse(Long averageSeconds, Long medianSeconds, int sampleSize) {

        static TimeMetricResponse from(TimeMetric metric) {
            return new TimeMetricResponse(metric.averageSeconds(), metric.medianSeconds(), metric.sampleSize());
        }
    }
}
