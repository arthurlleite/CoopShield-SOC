package com.coopshield.soc.risk.application;

import com.coopshield.soc.risk.domain.RiskAssessment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiskAssessmentRepository {

    void save(RiskAssessment assessment);

    List<RiskAssessment> findByCorrelationId(String correlationId);

    List<RiskAssessment> findAll();

    Optional<RiskAssessment> findById(UUID assessmentId);
}
