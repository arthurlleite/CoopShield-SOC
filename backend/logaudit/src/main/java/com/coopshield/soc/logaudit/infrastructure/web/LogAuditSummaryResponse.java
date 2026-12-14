package com.coopshield.soc.logaudit.infrastructure.web;

import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.domain.model.RiskLevel;

import java.time.Instant;
import java.util.Map;

/**
 * Resumo de um relatorio, com links para os formatos de exportacao.
 */
public record LogAuditSummaryResponse(
        String reportId,
        String title,
        Instant generatedAt,
        String generatedBy,
        String trigger,
        Instant periodStart,
        Instant periodEnd,
        int parsedRecords,
        int parseErrors,
        int findingCount,
        int overallRiskScore,
        RiskLevel overallRiskLevel,
        Map<String, String> links
) {

    public static LogAuditSummaryResponse from(LogAuditReport r) {
        String base = "/api/v1/audit/log-audits/" + r.reportId();
        return new LogAuditSummaryResponse(r.reportId(), r.title(), r.generatedAt(), r.generatedBy(), r.trigger(),
                r.periodStart(), r.periodEnd(), r.parsedRecords(), r.parseErrors(), r.findings().size(),
                r.overallRiskScore(), r.overallRiskLevel(), Map.of(
                        "self", base,
                        "html", base + "/report.html",
                        "markdown", base + "/report.md",
                        "csv", base + "/records.csv",
                        "ndjson", base + "/records.ndjson"));
    }
}
