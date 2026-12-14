package com.coopshield.soc.incident.application;

import com.coopshield.soc.incident.domain.SocMetrics;
import com.coopshield.soc.incident.domain.SocMetricsCalculator;

import java.time.Clock;

/**
 * Metricas do dashboard do SOC (RF-16). Fica em {@code incident} porque
 * este e o unico modulo que ja conhece alertas (pela porta
 * {@link LinkedAlertsPort}) e incidentes - ver
 * docs/adr/ADR-017-alertas-incidentes-playbooks.md. Le as colecoes inteiras:
 * aceitavel para o volume sintetico do MVP.
 */
public class SocMetricsService {

    private final IncidentRepository incidents;
    private final LinkedAlertsPort alerts;
    private final SocMetricsCalculator calculator;
    private final Clock clock;

    public SocMetricsService(IncidentRepository incidents, LinkedAlertsPort alerts, SocMetricsCalculator calculator,
                             Clock clock) {
        this.incidents = incidents;
        this.alerts = alerts;
        this.calculator = calculator;
        this.clock = clock;
    }

    public SocMetrics current() {
        return calculator.calculate(alerts.findAll(), incidents.findAll(), clock.instant());
    }
}
