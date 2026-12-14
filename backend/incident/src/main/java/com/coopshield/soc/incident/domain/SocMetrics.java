package com.coopshield.soc.incident.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Metricas operacionais do SOC (RF-16), derivadas dos alertas e incidentes
 * persistidos. Os mapas trazem todas as chaves do respectivo enum (zero
 * quando nao ha ocorrencia), em ordem estavel, para o dashboard.
 *
 * <ul>
 *   <li>{@code mttd}: deteccao da regra ({@code detectedAt}) ate a criacao do alerta;</li>
 *   <li>{@code mtta}: criacao do alerta ate o reconhecimento ({@code acknowledgedAt});</li>
 *   <li>{@code mttr}: abertura do incidente ate o encerramento ({@code closedAt}).</li>
 * </ul>
 */
public record SocMetrics(
        Instant generatedAt,
        long activeAlerts,
        Map<String, Long> activeAlertsByStatus,
        Map<String, Long> activeAlertsBySeverity,
        Map<String, Long> alertsByStatus,
        long openIncidents,
        Map<String, Long> openIncidentsBySeverity,
        Map<String, Long> incidentsByStatus,
        long criticalOpenIncidents,
        TimeMetric mttd,
        TimeMetric mtta,
        TimeMetric mttr
) {

    public SocMetrics {
        Objects.requireNonNull(generatedAt, "generatedAt must not be null");
        Objects.requireNonNull(mttd, "mttd must not be null");
        Objects.requireNonNull(mtta, "mtta must not be null");
        Objects.requireNonNull(mttr, "mttr must not be null");
        activeAlertsByStatus = ordered(activeAlertsByStatus);
        activeAlertsBySeverity = ordered(activeAlertsBySeverity);
        alertsByStatus = ordered(alertsByStatus);
        openIncidentsBySeverity = ordered(openIncidentsBySeverity);
        incidentsByStatus = ordered(incidentsByStatus);
    }

    private static Map<String, Long> ordered(Map<String, Long> counts) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(counts));
    }
}
