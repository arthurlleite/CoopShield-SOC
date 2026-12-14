package com.coopshield.soc.logaudit.infrastructure.web;

import com.coopshield.soc.logaudit.application.InvalidLogAuditRequestException;
import com.coopshield.soc.logaudit.application.LogAuditService;
import com.coopshield.soc.logaudit.application.LogSource;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.infrastructure.report.CsvRecordExporter;
import com.coopshield.soc.logaudit.infrastructure.report.EcsNdjsonExporter;
import com.coopshield.soc.logaudit.infrastructure.report.HtmlReportRenderer;
import com.coopshield.soc.logaudit.infrastructure.report.MarkdownReportRenderer;
import com.coopshield.soc.logaudit.infrastructure.sample.SampleLogGenerator;
import com.coopshield.soc.sharedkernel.identity.AuthenticatedPrincipal;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * API da auditoria automatizada de logs (perfis AUDITOR e SOC_MANAGER - ver
 * docs/architecture/roles-permissions.md).
 */
@RestController
@RequestMapping("/api/v1/audit/log-audits")
public class LogAuditController {

    private static final MediaType MARKDOWN = MediaType.parseMediaType("text/markdown;charset=UTF-8");
    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");
    private static final MediaType NDJSON = MediaType.parseMediaType("application/x-ndjson;charset=UTF-8");

    private final LogAuditService service;
    private final HtmlReportRenderer htmlRenderer;
    private final MarkdownReportRenderer markdownRenderer;
    private final CsvRecordExporter csvExporter;
    private final EcsNdjsonExporter ndjsonExporter;

    public LogAuditController(LogAuditService service, HtmlReportRenderer htmlRenderer,
                              MarkdownReportRenderer markdownRenderer, CsvRecordExporter csvExporter,
                              EcsNdjsonExporter ndjsonExporter) {
        this.service = service;
        this.htmlRenderer = htmlRenderer;
        this.markdownRenderer = markdownRenderer;
        this.csvExporter = csvExporter;
        this.ndjsonExporter = ndjsonExporter;
    }

    /** Audita arquivos enviados (multipart, campo "files"). */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<LogAuditSummaryResponse> upload(@RequestPart("files") List<MultipartFile> files,
                                                          @RequestParam(required = false) String title,
                                                          @AuthenticationPrincipal AuthenticatedPrincipal principal)
            throws IOException {
        List<LogSource> sources = new ArrayList<>();
        for (MultipartFile file : files) {
            String name = file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()
                    ? "upload-" + (sources.size() + 1) : sanitize(file.getOriginalFilename());
            sources.add(new LogSource(name, new String(file.getBytes(), StandardCharsets.UTF_8)));
        }
        LogAuditReport report = service.generate(sources, title == null || title.isBlank()
                ? "Auditoria de logs sob demanda" : title, principal.username(), LogAuditService.TRIGGER_API);
        return ResponseEntity.status(HttpStatus.CREATED).body(LogAuditSummaryResponse.from(report));
    }

    /** Executa a auditoria sobre o conjunto sintetico de demonstracao (uma intrusao completa). */
    @PostMapping("/sample")
    public ResponseEntity<LogAuditSummaryResponse> sample(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        LocalDate day = date == null ? SampleLogGenerator.DEFAULT_DATE : date;
        LogAuditReport report = service.generate(SampleLogGenerator.generate(day),
                "Auditoria de logs - conjunto sintetico " + day, principal.username(),
                LogAuditService.TRIGGER_SAMPLE);
        return ResponseEntity.status(HttpStatus.CREATED).body(LogAuditSummaryResponse.from(report));
    }

    @GetMapping
    public List<LogAuditSummaryResponse> list(@RequestParam(defaultValue = "20") int limit) {
        return service.recent(limit).stream().map(LogAuditSummaryResponse::from).toList();
    }

    /** Relatorio completo em JSON; os registros normalizados so vem com {@code includeRecords=true}. */
    @GetMapping("/{reportId}")
    public LogAuditReport report(@PathVariable String reportId,
                                 @RequestParam(defaultValue = "false") boolean includeRecords) {
        LogAuditReport r = find(reportId);
        if (includeRecords) {
            return r;
        }
        return new LogAuditReport(r.reportId(), r.title(), r.generatedAt(), r.generatedBy(), r.trigger(),
                r.periodStart(), r.periodEnd(), r.timezone(), r.sources(), r.totalLines(), r.parsedRecords(),
                r.parseErrors(), r.assetsInInventory(), r.overallRiskScore(), r.overallRiskLevel(),
                r.executiveSummary(), r.findings(), r.riskMatrix(), r.kris(), r.actionPlan(), r.timeline(),
                r.userActivity(), r.networkSummary(), r.controlCoverage(), List.of());
    }

    @GetMapping(value = "/{reportId}/report.html", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> html(@PathVariable String reportId) {
        return file(htmlRenderer.render(find(reportId)), MediaType.parseMediaType("text/html;charset=UTF-8"),
                null, true);
    }

    @GetMapping("/{reportId}/report.md")
    public ResponseEntity<String> markdown(@PathVariable String reportId) {
        return file(markdownRenderer.render(find(reportId)), MARKDOWN, "auditoria-" + reportId + ".md", false);
    }

    @GetMapping("/{reportId}/records.csv")
    public ResponseEntity<String> csv(@PathVariable String reportId) {
        return file(csvExporter.export(find(reportId)), CSV, "evidencias-" + reportId + ".csv", false);
    }

    @GetMapping("/{reportId}/records.ndjson")
    public ResponseEntity<String> ndjson(@PathVariable String reportId) {
        return file(ndjsonExporter.export(find(reportId)), NDJSON, "ecs-" + reportId + ".ndjson", false);
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Void> notFound() {
        return ResponseEntity.notFound().build();
    }

    @ExceptionHandler(InvalidLogAuditRequestException.class)
    public ResponseEntity<Map<String, String>> badRequest(InvalidLogAuditRequestException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }

    private LogAuditReport find(String reportId) {
        return service.find(reportId).orElseThrow(() -> new NoSuchElementException(reportId));
    }

    private static ResponseEntity<String> file(String body, MediaType type, String downloadName, boolean sandbox) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(type);
        if (downloadName != null) {
            headers.setContentDisposition(ContentDisposition.attachment().filename(downloadName).build());
        }
        if (sandbox) {
            // O relatorio contem texto vindo de logs: mesmo com escape, nenhum script deve executar.
            headers.set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; img-src data:");
        }
        return new ResponseEntity<>(body, headers, HttpStatus.OK);
    }

    /** Mantem apenas o nome do arquivo (sem caminho), com caracteres seguros. */
    static String sanitize(String filename) {
        String base = filename.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        String safe = base.replaceAll("[^A-Za-z0-9._-]", "_");
        return safe.isBlank() ? "upload" : safe.substring(0, Math.min(120, safe.length()));
    }
}
