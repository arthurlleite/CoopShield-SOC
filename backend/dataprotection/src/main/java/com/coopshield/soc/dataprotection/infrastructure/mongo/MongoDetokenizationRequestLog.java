package com.coopshield.soc.dataprotection.infrastructure.mongo;

import com.coopshield.soc.dataprotection.application.DetokenizationRecord;
import com.coopshield.soc.dataprotection.application.DetokenizationRequestLog;
import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;

/** Adaptador MongoDB de {@link DetokenizationRequestLog} (colecao {@code detokenization_requests}). */
public class MongoDetokenizationRequestLog implements DetokenizationRequestLog {

    private final MongoTemplate mongoTemplate;

    public MongoDetokenizationRequestLog(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void record(DetokenizationRecord record) {
        mongoTemplate.insert(DetokenizationRequestDocument.fromDomain(record));
    }

    @Override
    public long countAttemptsSince(String actor, Instant since) {
        Query query = Query.query(Criteria.where("actor").is(actor)
                .and("requestedAt").gte(since)
                .and("reason").ne(DetokenizationDenialReason.RATE_LIMITED.name()));
        return mongoTemplate.count(query, DetokenizationRequestDocument.class);
    }

    @Override
    public List<DetokenizationRecord> findRecent(String actor, int limit) {
        Query query = actor == null ? new Query() : Query.query(Criteria.where("actor").is(actor));
        query.with(Sort.by(Sort.Direction.DESC, "requestedAt")).limit(limit);
        return mongoTemplate.find(query, DetokenizationRequestDocument.class).stream()
                .map(DetokenizationRequestDocument::toDomain)
                .toList();
    }
}
