package com.coopshield.soc.logaudit.infrastructure.mongo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Relatorio persistido em {@code log_audit_reports}. Os campos de listagem
 * ficam em colunas proprias (indexaveis); o relatorio completo vai em
 * {@code payload} como JSON, preservando exatamente o que foi entregue ao
 * auditor (evidencia imutavel do que o relatorio dizia na data).
 */
@Document(collection = "log_audit_reports")
public class LogAuditReportDocument {

    @Id
    private String id;

    @Indexed
    private Instant generatedAt;

    private String title;
    private String generatedBy;
    private String trigger;
    private String overallRiskLevel;
    private int overallRiskScore;
    private int findingCount;
    private String payload;

    protected LogAuditReportDocument() {
    }

    public LogAuditReportDocument(String id, Instant generatedAt, String title, String generatedBy, String trigger,
                                  String overallRiskLevel, int overallRiskScore, int findingCount, String payload) {
        this.id = id;
        this.generatedAt = generatedAt;
        this.title = title;
        this.generatedBy = generatedBy;
        this.trigger = trigger;
        this.overallRiskLevel = overallRiskLevel;
        this.overallRiskScore = overallRiskScore;
        this.findingCount = findingCount;
        this.payload = payload;
    }

    public String getId() {
        return id;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }

    public String getTitle() {
        return title;
    }

    public String getGeneratedBy() {
        return generatedBy;
    }

    public String getTrigger() {
        return trigger;
    }

    public String getOverallRiskLevel() {
        return overallRiskLevel;
    }

    public int getOverallRiskScore() {
        return overallRiskScore;
    }

    public int getFindingCount() {
        return findingCount;
    }

    public String getPayload() {
        return payload;
    }
}
