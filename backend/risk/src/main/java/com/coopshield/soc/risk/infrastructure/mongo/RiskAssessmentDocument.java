package com.coopshield.soc.risk.infrastructure.mongo;

import com.coopshield.soc.risk.domain.RiskAssessment;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Modelo de persistencia da colecao {@code risk_assessments} - reservada
 * para a Fase 7 (ver docs/adr/ADR-012-mongodb-real-fase-3.md e
 * docs/adr/ADR-015-motor-de-risco.md). Documentos gravados antes da Fase 8
 * nao possuem {@code evidenceEventIds}/{@code detectedAt}: na leitura, a
 * ausencia vira lista vazia e {@code computedAt}, respectivamente.
 */
@Document(collection = "risk_assessments")
public class RiskAssessmentDocument {

    @Id
    private String assessmentId;

    @Indexed
    private String matchId;

    private String ruleId;
    private String ruleName;

    @Indexed
    private String actorUserId;

    @Indexed
    private String correlationId;

    private String severity;
    private String mitreTactic;
    private String mitreTechnique;
    private String recommendedPlaybook;
    private int score;
    private List<RiskFactorDocument> factors;
    private List<String> evidenceEventIds;
    private Instant detectedAt;
    private Instant computedAt;

    protected RiskAssessmentDocument() {
        // Construtor exigido pelo Spring Data para materializacao via reflexao.
    }

    public RiskAssessmentDocument(String assessmentId, String matchId, String ruleId, String ruleName,
                                   String actorUserId, String correlationId, String severity, String mitreTactic,
                                   String mitreTechnique, String recommendedPlaybook, int score,
                                   List<RiskFactorDocument> factors, List<String> evidenceEventIds,
                                   Instant detectedAt, Instant computedAt) {
        this.assessmentId = assessmentId;
        this.matchId = matchId;
        this.ruleId = ruleId;
        this.ruleName = ruleName;
        this.actorUserId = actorUserId;
        this.correlationId = correlationId;
        this.severity = severity;
        this.mitreTactic = mitreTactic;
        this.mitreTechnique = mitreTechnique;
        this.recommendedPlaybook = recommendedPlaybook;
        this.score = score;
        this.factors = factors;
        this.evidenceEventIds = evidenceEventIds;
        this.detectedAt = detectedAt;
        this.computedAt = computedAt;
    }

    public static RiskAssessmentDocument fromDomain(RiskAssessment assessment) {
        return new RiskAssessmentDocument(
                assessment.assessmentId().toString(), assessment.matchId().toString(), assessment.ruleId(),
                assessment.ruleName(), assessment.actorUserId(), assessment.correlationId(), assessment.severity(),
                assessment.mitreTactic(), assessment.mitreTechnique(), assessment.recommendedPlaybook(),
                assessment.score(), assessment.factors().stream().map(RiskFactorDocument::fromDomain).toList(),
                assessment.evidenceEventIds(), assessment.detectedAt(), assessment.computedAt());
    }

    public RiskAssessment toDomain() {
        return new RiskAssessment(
                UUID.fromString(assessmentId), UUID.fromString(matchId), ruleId, ruleName, actorUserId,
                correlationId, severity, mitreTactic, mitreTechnique, recommendedPlaybook, score,
                factors.stream().map(RiskFactorDocument::toDomain).toList(),
                evidenceEventIds == null ? List.of() : evidenceEventIds,
                detectedAt == null ? computedAt : detectedAt, computedAt);
    }
}
