package com.coopshield.soc.incident.infrastructure.mongo;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.stereotype.Component;

/**
 * Cria explicitamente os indices da colecao {@code incidents} (operacao
 * idempotente): {@code status + severity + createdAt} para a lista do
 * Incident Workspace, {@code alertIds} (multikey) para localizar o incidente
 * de um alerta e {@code correlationIds} para rastreabilidade.
 */
@Component
public class IncidentMongoIndexes implements InitializingBean {

    private final MongoTemplate mongoTemplate;

    public IncidentMongoIndexes(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void afterPropertiesSet() {
        IndexOperations indexes = mongoTemplate.indexOps(IncidentDocument.class);
        indexes.createIndex(new Index().on("status", Sort.Direction.ASC).on("severity", Sort.Direction.ASC)
                .on("createdAt", Sort.Direction.DESC).named("incidents_status_severity_createdAt"));
        indexes.createIndex(new Index("alertIds", Sort.Direction.ASC).named("incidents_alertIds"));
        indexes.createIndex(new Index("correlationIds", Sort.Direction.ASC).named("incidents_correlationIds"));
    }
}
