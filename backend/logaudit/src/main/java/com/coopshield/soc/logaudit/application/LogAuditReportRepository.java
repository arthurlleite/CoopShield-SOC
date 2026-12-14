package com.coopshield.soc.logaudit.application;

import com.coopshield.soc.logaudit.domain.model.LogAuditReport;

import java.util.List;
import java.util.Optional;

/**
 * Persistencia dos relatorios de auditoria de logs.
 */
public interface LogAuditReportRepository {

    void save(LogAuditReport report);

    Optional<LogAuditReport> findById(String reportId);

    /** Relatorios mais recentes primeiro. */
    List<LogAuditReport> findRecent(int limit);
}
