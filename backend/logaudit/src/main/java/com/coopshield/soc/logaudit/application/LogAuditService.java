package com.coopshield.soc.logaudit.application;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.audit.domain.AuditEventType;
import com.coopshield.soc.logaudit.domain.analysis.LogAuditAnalyzer;
import com.coopshield.soc.logaudit.domain.model.AuditDataset;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Caso de uso "gerar auditoria de logs": le as fontes, analisa, persiste o
 * relatorio e registra na trilha de auditoria do proprio sistema quem gerou,
 * quando e com que resultado (a auditoria tambem e auditada).
 */
public class LogAuditService {

    public static final String TRIGGER_API = "API";
    public static final String TRIGGER_SAMPLE = "SAMPLE";
    public static final String TRIGGER_SCHEDULED = "SCHEDULED";

    private final LogDatasetReader reader;
    private final LogAuditAnalyzer analyzer;
    private final LogAuditReportRepository repository;
    private final AuditPort auditPort;
    private final Clock clock;
    private final long maxTotalBytes;

    public LogAuditService(LogDatasetReader reader, LogAuditAnalyzer analyzer, LogAuditReportRepository repository,
                           AuditPort auditPort, Clock clock, long maxTotalBytes) {
        this.reader = reader;
        this.analyzer = analyzer;
        this.repository = repository;
        this.auditPort = auditPort;
        this.clock = clock;
        this.maxTotalBytes = maxTotalBytes;
    }

    public LogAuditReport generate(List<LogSource> sources, String title, String requestedBy, String trigger) {
        validate(sources);
        AuditDataset dataset = reader.read(sources);
        LogAuditReport report = analyzer.analyze(dataset, title, requestedBy, trigger, clock.instant());
        repository.save(report);
        auditPort.record(AuditEvent.of(AuditEventType.LOG_AUDIT_REPORT_GENERATED, requestedBy, Map.of(
                "reportId", report.reportId(),
                "trigger", trigger,
                "sources", String.valueOf(sources.size()),
                "records", String.valueOf(report.parsedRecords()),
                "findings", String.valueOf(report.findings().size()),
                "overallRiskLevel", report.overallRiskLevel().name())));
        return report;
    }

    public Optional<LogAuditReport> find(String reportId) {
        return repository.findById(reportId);
    }

    public List<LogAuditReport> recent(int limit) {
        return repository.findRecent(Math.max(1, Math.min(100, limit)));
    }

    private void validate(List<LogSource> sources) {
        if (sources == null || sources.isEmpty()) {
            throw new InvalidLogAuditRequestException("Informe ao menos uma fonte de log");
        }
        long total = sources.stream().mapToLong(s -> s.content().length()).sum();
        if (total == 0) {
            throw new InvalidLogAuditRequestException("As fontes de log estao vazias");
        }
        if (total > maxTotalBytes) {
            throw new InvalidLogAuditRequestException("Volume acima do limite de " + maxTotalBytes
                    + " caracteres por auditoria");
        }
    }
}
