package com.coopshield.soc.incident.infrastructure;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.incident.application.IncidentEventPublisher;
import com.coopshield.soc.incident.application.IncidentRepository;
import com.coopshield.soc.incident.application.IncidentService;
import com.coopshield.soc.incident.application.LinkedAlertsPort;
import com.coopshield.soc.incident.application.PlaybookPort;
import com.coopshield.soc.incident.application.SocMetricsService;
import com.coopshield.soc.incident.domain.SocMetricsCalculator;
import com.coopshield.soc.incident.infrastructure.kafka.IncidentTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

/**
 * Composicao dos beans do modulo incident e declaracao do topico
 * {@code security.incidents} - ver docs/adr/ADR-017-alertas-incidentes-playbooks.md.
 */
@Configuration
public class IncidentConfiguration {

    @Bean
    public IncidentService incidentService(IncidentRepository incidentRepository, LinkedAlertsPort linkedAlertsPort,
                                           PlaybookPort playbookPort, IncidentEventPublisher incidentEventPublisher,
                                           AuditPort auditPort) {
        return new IncidentService(incidentRepository, linkedAlertsPort, playbookPort, incidentEventPublisher,
                auditPort, Clock.systemUTC());
    }

    @Bean
    public SocMetricsService socMetricsService(IncidentRepository incidentRepository,
                                               LinkedAlertsPort linkedAlertsPort) {
        return new SocMetricsService(incidentRepository, linkedAlertsPort, new SocMetricsCalculator(),
                Clock.systemUTC());
    }

    @Bean
    public NewTopic incidentsTopic() {
        return TopicBuilder.name(IncidentTopics.INCIDENTS).partitions(3).replicas(1).build();
    }
}
