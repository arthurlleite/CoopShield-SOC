package com.coopshield.soc.logaudit.infrastructure.mongo;

import com.coopshield.soc.logaudit.application.LogAuditService;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.infrastructure.sample.SampleLogGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prova o caso de uso completo contra MongoDB real: o relatorio volta do
 * banco identico ao gerado, e a geracao fica registrada em {@code audit_logs}.
 */
@SpringBootTest
@Testcontainers
class MongoLogAuditReportRepositoryIntegrationTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO_DB_CONTAINER = new MongoDBContainer("mongo:7");

    @Autowired
    private LogAuditService service;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void reportRoundTripsThroughMongoAndTheGenerationIsAudited() {
        LogAuditReport generated = service.generate(SampleLogGenerator.generate(SampleLogGenerator.DEFAULT_DATE),
                "Integracao", "synthetic-auditor-01", LogAuditService.TRIGGER_SAMPLE);

        LogAuditReport loaded = service.find(generated.reportId()).orElseThrow();

        assertThat(loaded.findings()).isEqualTo(generated.findings());
        assertThat(loaded.kris()).isEqualTo(generated.kris());
        assertThat(loaded.records()).hasSameSizeAs(generated.records());
        assertThat(service.recent(5)).extracting(LogAuditReport::reportId).contains(generated.reportId());
        assertThat(mongoTemplate.count(Query.query(Criteria.where("eventType").is("LOG_AUDIT_REPORT_GENERATED")
                .and("actor").is("synthetic-auditor-01")), "audit_logs")).isEqualTo(1);
    }
}
