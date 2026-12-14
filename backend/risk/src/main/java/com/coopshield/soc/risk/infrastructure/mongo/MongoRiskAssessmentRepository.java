package com.coopshield.soc.risk.infrastructure.mongo;

import com.coopshield.soc.risk.application.RiskAssessmentRepository;
import com.coopshield.soc.risk.domain.RiskAssessment;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class MongoRiskAssessmentRepository implements RiskAssessmentRepository {

    private final SpringDataRiskAssessmentMongoRepository springDataRepository;

    public MongoRiskAssessmentRepository(SpringDataRiskAssessmentMongoRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public void save(RiskAssessment assessment) {
        springDataRepository.save(RiskAssessmentDocument.fromDomain(assessment));
    }

    @Override
    public List<RiskAssessment> findByCorrelationId(String correlationId) {
        return springDataRepository.findByCorrelationId(correlationId).stream()
                .map(RiskAssessmentDocument::toDomain).toList();
    }

    @Override
    public List<RiskAssessment> findAll() {
        return springDataRepository.findAll().stream().map(RiskAssessmentDocument::toDomain).toList();
    }

    @Override
    public Optional<RiskAssessment> findById(UUID assessmentId) {
        return springDataRepository.findById(assessmentId.toString()).map(RiskAssessmentDocument::toDomain);
    }
}
