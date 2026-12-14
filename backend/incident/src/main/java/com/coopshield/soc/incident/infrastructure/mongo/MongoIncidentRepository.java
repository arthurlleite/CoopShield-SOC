package com.coopshield.soc.incident.infrastructure.mongo;

import com.coopshield.soc.incident.application.ConcurrentIncidentUpdateException;
import com.coopshield.soc.incident.application.IncidentRepository;
import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.IncidentStatus;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class MongoIncidentRepository implements IncidentRepository {

    private final SpringDataIncidentMongoRepository springDataRepository;
    private final MongoTemplate mongoTemplate;

    public MongoIncidentRepository(SpringDataIncidentMongoRepository springDataRepository,
                                   MongoTemplate mongoTemplate) {
        this.springDataRepository = springDataRepository;
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Incident save(Incident incident) {
        try {
            return springDataRepository.save(IncidentDocument.fromDomain(incident)).toDomain();
        } catch (OptimisticLockingFailureException conflict) {
            throw new ConcurrentIncidentUpdateException(
                    "Incident " + incident.incidentId() + " was modified concurrently", conflict);
        }
    }

    @Override
    public Optional<Incident> findById(UUID incidentId) {
        return springDataRepository.findById(incidentId.toString()).map(IncidentDocument::toDomain);
    }

    @Override
    public List<Incident> search(IncidentStatus status, IncidentSeverity severity, int limit) {
        Query query = new Query();
        if (status != null) {
            query.addCriteria(Criteria.where("status").is(status.name()));
        }
        if (severity != null) {
            query.addCriteria(Criteria.where("severity").is(severity.name()));
        }
        query.with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(limit);
        return mongoTemplate.find(query, IncidentDocument.class).stream().map(IncidentDocument::toDomain).toList();
    }

    @Override
    public List<Incident> findAll() {
        return springDataRepository.findAll().stream().map(IncidentDocument::toDomain).toList();
    }
}
