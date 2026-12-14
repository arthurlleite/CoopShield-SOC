package com.coopshield.soc.risk.infrastructure.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

interface SpringDataRiskAssessmentMongoRepository extends MongoRepository<RiskAssessmentDocument, String> {

    List<RiskAssessmentDocument> findByCorrelationId(String correlationId);
}
