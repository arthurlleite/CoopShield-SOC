package com.coopshield.soc.alert.infrastructure.mongo;

import com.coopshield.soc.alert.application.AlertRepository;
import com.coopshield.soc.alert.application.ConcurrentAlertUpdateException;
import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.alert.domain.AlertStatus;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class MongoAlertRepository implements AlertRepository {

    private final SpringDataAlertMongoRepository springDataRepository;
    private final MongoTemplate mongoTemplate;

    public MongoAlertRepository(SpringDataAlertMongoRepository springDataRepository, MongoTemplate mongoTemplate) {
        this.springDataRepository = springDataRepository;
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public boolean insertIfAbsent(Alert alert) {
        try {
            mongoTemplate.insert(AlertDocument.fromDomain(alert));
            return true;
        } catch (DuplicateKeyException duplicate) {
            return false;
        }
    }

    @Override
    public Alert save(Alert alert) {
        try {
            return springDataRepository.save(AlertDocument.fromDomain(alert)).toDomain();
        } catch (OptimisticLockingFailureException conflict) {
            throw new ConcurrentAlertUpdateException("Alert " + alert.alertId() + " was modified concurrently", conflict);
        }
    }

    @Override
    public Optional<Alert> findById(UUID alertId) {
        return springDataRepository.findById(alertId.toString()).map(AlertDocument::toDomain);
    }

    @Override
    public Optional<Alert> findByMatchId(UUID matchId) {
        return springDataRepository.findByMatchId(matchId.toString()).map(AlertDocument::toDomain);
    }

    @Override
    public List<Alert> findByIds(Collection<UUID> alertIds) {
        List<String> ids = alertIds.stream().map(UUID::toString).toList();
        return springDataRepository.findAllById(ids).stream().map(AlertDocument::toDomain).toList();
    }

    @Override
    public List<Alert> search(AlertStatus status, AlertSeverity severity, int limit) {
        Query query = new Query();
        if (status != null) {
            query.addCriteria(Criteria.where("status").is(status.name()));
        }
        if (severity != null) {
            query.addCriteria(Criteria.where("severity").is(severity.name()));
        }
        query.with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(limit);
        return mongoTemplate.find(query, AlertDocument.class).stream().map(AlertDocument::toDomain).toList();
    }

    @Override
    public List<Alert> findAll() {
        return springDataRepository.findAll().stream().map(AlertDocument::toDomain).toList();
    }
}
