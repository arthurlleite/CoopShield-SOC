package com.coopshield.soc.logaudit;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Bootstrap minimo dos testes {@code @SpringBootTest} deste modulo. Escaneia
 * tambem {@code audit}, que fornece a {@code AuditPort} real (MongoDB) usada
 * pelo servico de auditoria de logs.
 */
@SpringBootApplication(scanBasePackages = {"com.coopshield.soc.logaudit", "com.coopshield.soc.audit"})
@EnableMongoRepositories(basePackages = {"com.coopshield.soc.logaudit", "com.coopshield.soc.audit"})
class TestLogAuditApplication {
}
