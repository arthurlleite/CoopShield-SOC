package com.coopshield.soc.dataprotection;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Bootstrap minimo dos testes {@code @SpringBootTest} deste modulo. Escaneia
 * tambem {@code audit}, que fornece a {@code AuditPort} real (MongoDB) usada
 * pela destokenizacao - mesmo padrao de TestLogAuditApplication.
 */
@SpringBootApplication(scanBasePackages = {"com.coopshield.soc.dataprotection", "com.coopshield.soc.audit"})
@EnableMongoRepositories(basePackages = "com.coopshield.soc.audit")
class TestDataProtectionApplication {
}
