package com.coopshield.soc.alert.infrastructure;

import com.coopshield.soc.alert.application.AlertRepository;
import com.coopshield.soc.alert.application.AlertService;
import com.coopshield.soc.audit.application.AuditPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Composicao dos beans do modulo alert - ver
 * docs/adr/ADR-017-alertas-incidentes-playbooks.md. Este modulo nao produz
 * topico proprio: consome {@code security.risk-scores} (declarado por
 * {@code risk}).
 */
@Configuration
public class AlertConfiguration {

    @Bean
    public AlertService alertService(AlertRepository alertRepository, AuditPort auditPort) {
        return new AlertService(alertRepository, auditPort, Clock.systemUTC());
    }
}
