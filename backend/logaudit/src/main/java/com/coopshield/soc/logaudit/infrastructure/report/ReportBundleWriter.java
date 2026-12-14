package com.coopshield.soc.logaudit.infrastructure.report;

import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Grava o pacote completo de uma auditoria em um diretorio: relatorio HTML e
 * Markdown, JSON integral, planilha CSV de evidencias e NDJSON ECS.
 */
public final class ReportBundleWriter {

    private final ObjectMapper mapper;
    private final HtmlReportRenderer html = new HtmlReportRenderer();
    private final MarkdownReportRenderer markdown = new MarkdownReportRenderer();
    private final CsvRecordExporter csv = new CsvRecordExporter();
    private final EcsNdjsonExporter ndjson;

    public ReportBundleWriter(ObjectMapper mapper) {
        this.mapper = mapper;
        this.ndjson = new EcsNdjsonExporter(mapper);
    }

    public List<Path> write(LogAuditReport report, Path directory) throws IOException {
        Files.createDirectories(directory);
        Path htmlFile = directory.resolve("report.html");
        Path mdFile = directory.resolve("report.md");
        Path jsonFile = directory.resolve("report.json");
        Path csvFile = directory.resolve("records.csv");
        Path ndjsonFile = directory.resolve("records.ndjson");
        Files.writeString(htmlFile, html.render(report), StandardCharsets.UTF_8);
        Files.writeString(mdFile, markdown.render(report), StandardCharsets.UTF_8);
        Files.writeString(jsonFile, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(report),
                StandardCharsets.UTF_8);
        Files.writeString(csvFile, csv.export(report), StandardCharsets.UTF_8);
        Files.writeString(ndjsonFile, ndjson.export(report), StandardCharsets.UTF_8);
        return List.of(htmlFile, mdFile, jsonFile, csvFile, ndjsonFile);
    }
}
