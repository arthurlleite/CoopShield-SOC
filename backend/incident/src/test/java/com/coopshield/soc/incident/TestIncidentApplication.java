package com.coopshield.soc.incident;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Bootstrap minimo dos testes {@code @SpringBootTest} deste modulo. Escaneia
 * tambem {@code alert} e {@code playbook} (adaptados pelas portas do
 * incidente) e {@code audit} (que fornece a {@code AuditPort} real).
 */
@SpringBootApplication(scanBasePackages = {"com.coopshield.soc.incident", "com.coopshield.soc.alert",
        "com.coopshield.soc.playbook", "com.coopshield.soc.audit"})
@EnableMongoRepositories(basePackages = {"com.coopshield.soc.incident", "com.coopshield.soc.alert",
        "com.coopshield.soc.audit"})
class TestIncidentApplication {
}
