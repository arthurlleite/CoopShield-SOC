package com.coopshield.soc.logaudit.infrastructure.cli;

import com.coopshield.soc.logaudit.application.LogSource;
import com.coopshield.soc.logaudit.domain.analysis.AnalysisSettings;
import com.coopshield.soc.logaudit.domain.analysis.LogAuditAnalyzer;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.infrastructure.SyntheticGeoIpResolver;
import com.coopshield.soc.logaudit.infrastructure.parsing.MultiFormatLogReader;
import com.coopshield.soc.logaudit.infrastructure.report.ReportBundleWriter;
import com.coopshield.soc.logaudit.infrastructure.sample.SampleLogGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Linha de comando da auditoria de logs, sem Spring, MongoDB ou Kafka -
 * para rodar em um servidor de logs, em um pipeline de CI ou via cron/Agendador
 * de Tarefas:
 * <pre>
 * java -cp logaudit.jar ...LogAuditCli --input /var/log/coleta --output ./auditoria
 * java -cp logaudit.jar ...LogAuditCli --sample --date 2026-12-10 --output ./auditoria --write-sample-logs ./logs
 * </pre>
 * Codigo de saida: 0 sem achados altos/criticos, 2 quando ha achado alto ou
 * critico (permite quebrar um pipeline automatizado).
 */
public final class LogAuditCli {

    private LogAuditCli() {
    }

    public static void main(String[] args) throws IOException {
        Path input = null;
        Path output = Path.of("log-audit-output");
        Path writeSampleLogs = null;
        boolean sample = false;
        LocalDate date = SampleLogGenerator.DEFAULT_DATE;
        Instant generatedAt = null;
        String generatedBy = "coopshield-cli";
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--input" -> input = Path.of(args[++i]);
                case "--output" -> output = Path.of(args[++i]);
                case "--sample" -> sample = true;
                case "--date" -> date = LocalDate.parse(args[++i]);
                case "--write-sample-logs" -> writeSampleLogs = Path.of(args[++i]);
                case "--generated-at" -> generatedAt = Instant.parse(args[++i]);
                case "--generated-by" -> generatedBy = args[++i];
                default -> {
                    System.err.println("Uso: --input <dir> | --sample [--date AAAA-MM-DD] [--write-sample-logs <dir>]"
                            + " [--output <dir>] [--generated-at <ISO-8601>] [--generated-by <nome>]");
                    System.exit(64);
                }
            }
        }
        List<LogSource> sources;
        if (sample) {
            sources = SampleLogGenerator.generate(date);
            if (writeSampleLogs != null) {
                Files.createDirectories(writeSampleLogs);
                for (LogSource source : sources) {
                    Files.writeString(writeSampleLogs.resolve(source.name()), source.content(), StandardCharsets.UTF_8);
                }
            }
        } else if (input != null) {
            sources = readDirectory(input);
        } else {
            System.err.println("Informe --input <dir> ou --sample");
            System.exit(64);
            return;
        }

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        LogAuditAnalyzer analyzer = new LogAuditAnalyzer(AnalysisSettings.defaults(), new SyntheticGeoIpResolver());
        LogAuditReport report = analyzer.analyze(new MultiFormatLogReader(mapper).read(sources),
                "Auditoria de logs - " + (sample ? "conjunto sintético " + date : input.getFileName()),
                generatedBy, "CLI", generatedAt != null ? generatedAt : Instant.now());
        List<Path> files = new ReportBundleWriter(mapper).write(report, output);

        System.out.println("Risco global: " + report.overallRiskLevel().label() + " (" + report.overallRiskScore()
                + "/100) - " + report.findings().size() + " achados, " + report.parsedRecords() + " eventos");
        report.findings().forEach(f -> System.out.println("  " + f.id() + " [" + f.riskLevel().label() + " "
                + f.riskScore() + "/25] " + f.title()));
        files.forEach(f -> System.out.println("  -> " + f.toAbsolutePath()));
        boolean severe = report.findings().stream().anyMatch(f -> f.riskScore() >= 12);
        System.exit(severe ? 2 : 0);
    }

    static List<LogSource> readDirectory(Path dir) throws IOException {
        List<LogSource> sources = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                String name = file.getFileName().toString().toLowerCase();
                if (name.endsWith(".log") || name.endsWith(".jsonl") || name.endsWith(".ndjson")
                        || name.endsWith(".csv") || name.endsWith(".txt")) {
                    sources.add(new LogSource(file.getFileName().toString(),
                            Files.readString(file, StandardCharsets.UTF_8)));
                }
            }
        }
        return sources;
    }
}
