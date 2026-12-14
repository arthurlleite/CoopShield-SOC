package com.coopshield.soc.dataprotection.infrastructure.mongo;

import com.coopshield.soc.audit.domain.AuditEventType;
import com.coopshield.soc.audit.infrastructure.mongo.MongoAuditLog;
import com.coopshield.soc.dataprotection.application.DataProtectionService;
import com.coopshield.soc.dataprotection.application.DetokenizationCommand;
import com.coopshield.soc.dataprotection.application.DetokenizationResult;
import com.coopshield.soc.dataprotection.application.DetokenizationService;
import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import com.coopshield.soc.sharedkernel.identity.Role;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prova os adaptadores MongoDB do modulo (colecoes {@code token_vault} e
 * {@code detokenization_requests}) e a auditoria real contra um MongoDB de
 * verdade (Testcontainers): o cofre guarda apenas o valor cifrado, a
 * gravacao e idempotente e a destokenizacao concedida/negada fica auditada.
 */
@SpringBootTest
@Testcontainers
class DataProtectionMongoIntegrationTest {

    private static final String CPF = "529.982.247-25";
    private static final String JUSTIFICATION = "Investigacao do incidente INC-2026-0007 de fraude";

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO_DB_CONTAINER = new MongoDBContainer("mongo:7");

    @Autowired
    private DataProtectionService protection;

    @Autowired
    private DetokenizationService detokenization;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private MongoAuditLog auditLog;

    @Test
    void vaultStoresOnlyCiphertextAndDetokenizationIsAuditedEndToEnd() {
        String token = protection.protect(Map.of("metadata.cpf", CPF)).get("metadata.cpf");
        protection.protect(Map.of("metadata.cpf", "52998224725"));

        assertThat(mongoTemplate.getCollection("token_vault").countDocuments(new Document("_id", token))).isEqualTo(1);
        Document stored = mongoTemplate.getCollection("token_vault").find(new Document("_id", token)).first();
        assertThat(stored.toJson()).doesNotContain(CPF).doesNotContain("52998224725");
        assertThat(stored.getString("keyId")).isEqualTo("local-dev-v1");

        DetokenizationResult granted = detokenization.detokenize(
                new DetokenizationCommand("synthetic-soc-analyst-01", Role.SOC_ANALYST, token, JUSTIFICATION, null));
        DetokenizationResult denied = detokenization.detokenize(
                new DetokenizationCommand("synthetic-employee-01", Role.EMPLOYEE, token, JUSTIFICATION, null));

        assertThat(granted.value()).isEqualTo(CPF);
        assertThat(denied.reason()).isEqualTo(DetokenizationDenialReason.ROLE_NOT_ALLOWED);
        assertThat(auditLog.findAll()).extracting(e -> e.eventType())
                .contains(AuditEventType.DETOKENIZATION_GRANTED, AuditEventType.DETOKENIZATION_DENIED);
        assertThat(detokenization.recent(null, 10)).hasSize(2);
        assertThat(mongoTemplate.getCollection("detokenization_requests").find().into(new java.util.ArrayList<>()).toString())
                .doesNotContain(CPF);
        assertThat(mongoTemplate.getCollection("audit_logs").find().into(new java.util.ArrayList<>()).toString())
                .doesNotContain(CPF);
    }
}
