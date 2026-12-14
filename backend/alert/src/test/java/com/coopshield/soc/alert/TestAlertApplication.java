package com.coopshield.soc.alert;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Bootstrap minimo dos testes {@code @SpringBootTest} deste modulo. Escaneia
 * tambem {@code audit}, que fornece a {@code AuditPort} real (MongoDB) usada
 * pelo servico de alertas - mesmo padrao de {@code TestLogAuditApplication}.
 */
@SpringBootApplication(scanBasePackages = {"com.coopshield.soc.alert", "com.coopshield.soc.audit"})
@EnableMongoRepositories(basePackages = {"com.coopshield.soc.alert", "com.coopshield.soc.audit"})
class TestAlertApplication {
}
