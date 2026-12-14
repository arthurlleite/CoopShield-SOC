package com.coopshield.soc.logaudit.infrastructure.scheduling;

import com.coopshield.soc.logaudit.application.LogAuditService;
import com.coopshield.soc.logaudit.application.LogSource;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.infrastructure.LogAuditProperties;
import com.coopshield.soc.logaudit.infrastructure.report.ReportBundleWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Auditoria periodica automatica: no horario do cron, le todos os logs que
 * chegaram na pasta de entrada (ex.: destino de um rsyslog/Filebeat), gera o
 * relatorio, grava o pacote (HTML/MD/JSON/CSV/NDJSON) na pasta de saida e
 * arquiva os arquivos auditados. Desligado por padrao
 * ({@code coopshield.logaudit.schedule.enabled}).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "coopshield.logaudit.schedule", name = "enabled", havingValue = "true")
public class ScheduledLogAuditJob {

    private static final Logger log = LoggerFactory.getLogger(ScheduledLogAuditJob.class);
    private static final Set<String> EXTENSIONS = Set.of(".log", ".jsonl", ".ndjson", ".csv", ".txt");
    private static final DateTimeFormatter FOLDER = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(ZoneOffset.UTC);

    private final LogAuditService service;
    private final ReportBundleWriter bundleWriter;
    private final LogAuditProperties.Schedule schedule;

    public ScheduledLogAuditJob(LogAuditService service, ReportBundleWriter bundleWriter,
                                LogAuditProperties properties) {
        this.service = service;
        this.bundleWriter = bundleWriter;
        this.schedule = properties.schedule();
    }

    @Scheduled(cron = "${coopshield.logaudit.schedule.cron:0 0 6 * * *}")
    public void run() {
        try {
            runOnce();
        } catch (IOException | RuntimeException e) {
            log.error("Scheduled log audit failed: {}", e.getClass().getSimpleName());
        }
    }

    /** Executa um ciclo; devolve o relatorio gerado ou {@code null} se nao havia logs novos. */
    public LogAuditReport runOnce() throws IOException {
        Path inbox = Path.of(required(schedule.inboxDir(), "inbox-dir"));
        Path outbox = Path.of(required(schedule.outboxDir(), "outbox-dir"));
        Path archive = Path.of(required(schedule.archiveDir(), "archive-dir"));
        Files.createDirectories(inbox);
        List<Path> files = pendingFiles(inbox);
        if (files.isEmpty()) {
            log.info("Scheduled log audit: no new files in inbox");
            return null;
        }
        List<LogSource> sources = new ArrayList<>();
        for (Path file : files) {
            sources.add(new LogSource(file.getFileName().toString(), Files.readString(file, StandardCharsets.UTF_8)));
        }
        LogAuditReport report = service.generate(sources, "Auditoria periodica automatizada de logs",
                "scheduler", LogAuditService.TRIGGER_SCHEDULED);
        String folder = FOLDER.format(report.generatedAt()) + "-" + report.reportId().substring(0, 8);
        bundleWriter.write(report, outbox.resolve(folder));
        Path archiveFolder = archive.resolve(folder);
        Files.createDirectories(archiveFolder);
        for (Path file : files) {
            Files.move(file, archiveFolder.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
        }
        log.info("Scheduled log audit {} done: {} files, {} findings, overall risk {}", report.reportId(),
                files.size(), report.findings().size(), report.overallRiskLevel());
        return report;
    }

    private static List<Path> pendingFiles(Path inbox) throws IOException {
        try (Stream<Path> stream = Files.list(inbox)) {
            return stream.filter(Files::isRegularFile)
                    .filter(p -> EXTENSIONS.stream().anyMatch(ext -> p.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(ext)))
                    .sorted()
                    .toList();
        }
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("coopshield.logaudit.schedule." + name + " must be set");
        }
        return value;
    }
}
