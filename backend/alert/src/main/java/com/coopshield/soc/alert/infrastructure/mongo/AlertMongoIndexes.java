package com.coopshield.soc.alert.infrastructure.mongo;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.stereotype.Component;

/**
 * Cria explicitamente os indices da colecao {@code alerts} na inicializacao
 * (operacao idempotente no MongoDB):
 * <ul>
 *   <li>{@code matchId} unico - idempotencia da criacao (RNF-11);</li>
 *   <li>{@code assessmentId} unico - uma pontuacao gera no maximo um alerta;</li>
 *   <li>{@code status + severity + createdAt} - filtros do Alert Center;</li>
 *   <li>{@code correlationId} e {@code incidentId} - rastreabilidade.</li>
 * </ul>
 */
@Component
public class AlertMongoIndexes implements InitializingBean {

    private final MongoTemplate mongoTemplate;

    public AlertMongoIndexes(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void afterPropertiesSet() {
        IndexOperations indexes = mongoTemplate.indexOps(AlertDocument.class);
        indexes.createIndex(new Index("matchId", Sort.Direction.ASC).unique().named("alerts_matchId_unique"));
        indexes.createIndex(new Index("assessmentId", Sort.Direction.ASC).unique()
                .named("alerts_assessmentId_unique"));
        indexes.createIndex(new Index().on("status", Sort.Direction.ASC).on("severity", Sort.Direction.ASC)
                .on("createdAt", Sort.Direction.DESC).named("alerts_status_severity_createdAt"));
        indexes.createIndex(new Index("correlationId", Sort.Direction.ASC).named("alerts_correlationId"));
        indexes.createIndex(new Index("incidentId", Sort.Direction.ASC).named("alerts_incidentId"));
    }
}
