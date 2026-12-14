package com.coopshield.soc.alert.infrastructure.mongo;

import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertPriority;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.alert.domain.AlertStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Modelo de persistencia da colecao {@code alerts}. Os indices (inclusive o
 * unico em {@code matchId}, base da idempotencia) sao criados explicitamente
 * por {@link AlertMongoIndexes}, pois a criacao automatica de indices do
 * Spring Data esta desligada por padrao. {@code version} e o controle de
 * concorrencia otimista.
 */
@Document(collection = "alerts")
public class AlertDocument {

    @Id
    private String alertId;

    private String assessmentId;
    private String matchId;
    private String ruleId;
    private String ruleName;
    private String actorUserId;
    private String correlationId;
    private String severity;
    private String priority;
    private String status;
    private String mitreTactic;
    private String mitreTechnique;
    private int riskScore;
    private List<AlertRiskFactorDocument> riskFactors;
    private List<String> evidenceEventIds;
    private String recommendedPlaybookId;
    private String assignee;
    private String incidentId;
    private Instant detectedAt;
    private Instant createdAt;
    private Instant acknowledgedAt;
    private Instant resolvedAt;
    private Instant updatedAt;
    private List<AlertTransitionDocument> history;

    @Version
    private Long version;

    protected AlertDocument() {
        // Construtor exigido pelo Spring Data para materializacao via reflexao.
    }

    public static AlertDocument fromDomain(Alert alert) {
        AlertDocument document = new AlertDocument();
        document.alertId = alert.alertId().toString();
        document.assessmentId = alert.assessmentId().toString();
        document.matchId = alert.matchId().toString();
        document.ruleId = alert.ruleId();
        document.ruleName = alert.ruleName();
        document.actorUserId = alert.actorUserId();
        document.correlationId = alert.correlationId();
        document.severity = alert.severity().name();
        document.priority = alert.priority().name();
        document.status = alert.status().name();
        document.mitreTactic = alert.mitreTactic();
        document.mitreTechnique = alert.mitreTechnique();
        document.riskScore = alert.riskScore();
        document.riskFactors = alert.riskFactors().stream().map(AlertRiskFactorDocument::fromDomain).toList();
        document.evidenceEventIds = alert.evidenceEventIds();
        document.recommendedPlaybookId = alert.recommendedPlaybookId();
        document.assignee = alert.assignee();
        document.incidentId = alert.incidentId() == null ? null : alert.incidentId().toString();
        document.detectedAt = alert.detectedAt();
        document.createdAt = alert.createdAt();
        document.acknowledgedAt = alert.acknowledgedAt();
        document.resolvedAt = alert.resolvedAt();
        document.updatedAt = alert.updatedAt();
        document.history = alert.history().stream().map(AlertTransitionDocument::fromDomain).toList();
        document.version = alert.version();
        return document;
    }

    public Alert toDomain() {
        return new Alert(UUID.fromString(alertId), UUID.fromString(assessmentId), UUID.fromString(matchId), ruleId,
                ruleName, actorUserId, correlationId, AlertSeverity.valueOf(severity), AlertPriority.valueOf(priority),
                AlertStatus.valueOf(status), mitreTactic, mitreTechnique, riskScore,
                riskFactors == null ? List.of() : riskFactors.stream().map(AlertRiskFactorDocument::toDomain).toList(),
                evidenceEventIds == null ? List.of() : evidenceEventIds, recommendedPlaybookId, assignee,
                incidentId == null ? null : UUID.fromString(incidentId), detectedAt, createdAt, acknowledgedAt,
                resolvedAt, updatedAt,
                history == null ? List.of() : history.stream().map(AlertTransitionDocument::toDomain).toList(),
                version);
    }
}
