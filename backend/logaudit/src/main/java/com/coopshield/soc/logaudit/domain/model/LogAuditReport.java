package com.coopshield.soc.logaudit.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Relatorio de auditoria de logs completo: escopo, sumario executivo,
 * achados com evidencias, matriz de risco, KRIs, plano de acao 5W2H, linha do
 * tempo, atividade por usuario, visao de rede, cobertura de controles e os
 * registros normalizados que sustentam tudo isso.
 */
public record LogAuditReport(
        String reportId,
        String title,
        Instant generatedAt,
        String generatedBy,
        String trigger,
        Instant periodStart,
        Instant periodEnd,
        String timezone,
        List<SourceSummary> sources,
        int totalLines,
        int parsedRecords,
        int parseErrors,
        int assetsInInventory,
        int overallRiskScore,
        RiskLevel overallRiskLevel,
        List<String> executiveSummary,
        List<AuditFinding> findings,
        List<List<Integer>> riskMatrix,
        List<KeyRiskIndicator> kris,
        List<ActionItem> actionPlan,
        List<TimelineEntry> timeline,
        List<UserActivity> userActivity,
        NetworkSummary networkSummary,
        List<ControlCoverage> controlCoverage,
        List<LogRecord> records
) {
}
