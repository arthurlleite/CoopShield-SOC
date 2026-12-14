package com.coopshield.soc.logaudit.infrastructure.report;

import com.coopshield.soc.logaudit.application.LogSource;
import com.coopshield.soc.logaudit.domain.analysis.AnalysisSettings;
import com.coopshield.soc.logaudit.domain.analysis.LogAuditAnalyzer;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.infrastructure.SyntheticGeoIpResolver;
import com.coopshield.soc.logaudit.infrastructure.parsing.MultiFormatLogReader;
import com.coopshield.soc.logaudit.infrastructure.sample.SampleLogGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReportRenderersTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private LogAuditReport analyze(List<LogSource> sources) {
        return new LogAuditAnalyzer(AnalysisSettings.defaults(), new SyntheticGeoIpResolver())
                .analyze(new MultiFormatLogReader(mapper).read(sources), "Relatorio <teste>", "junit", "TEST",
                        Instant.parse("2026-12-11T12:00:00Z"));
    }

    /** Logs sao entrada nao confiavel: um nome de usuario malicioso nao pode virar script no relatorio. */
    @Test
    void htmlEscapesEverythingThatComesFromLogs() {
        List<LogSource> sources = new ArrayList<>();
        StringBuilder auth = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            auth.append("{\"@timestamp\":\"2026-12-10T02:2").append(i).append(":00-03:00\",\"event.action\":\"user-login\",")
                    .append("\"event.outcome\":\"failure\",\"user.name\":\"<script>alert(1)</script>\",")
                    .append("\"source.ip\":\"203.0.113.9\"}\n");
        }
        sources.add(new LogSource("auth.jsonl", auth.toString()));

        String html = new HtmlReportRenderer().render(analyze(sources));

        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;alert(1)&lt;/script&gt;");
        assertThat(html).contains("Relatorio &lt;teste&gt;");
    }

    @Test
    void csvNeutralizesFormulaInjection() {
        String json = "{\"@timestamp\":\"2026-12-10T09:00:00-03:00\",\"event.action\":\"user-login\","
                + "\"event.outcome\":\"success\",\"user.name\":\"=HYPERLINK(\\\"http://x\\\")\",\"source.ip\":\"10.0.0.5\"}";
        String csv = new CsvRecordExporter().export(analyze(List.of(new LogSource("a.jsonl", json))));

        assertThat(csv).contains("\"'=HYPERLINK(\"\"http://x\"\")\"");
        assertThat(csv.lines().skip(1).findFirst().orElseThrow()).startsWith("2026-12-10,09:00:00,America/Sao_Paulo");
    }

    /** A persistencia (MongoDB) guarda o relatorio como JSON: ele precisa voltar identico. */
    @Test
    void reportSurvivesJsonRoundTrip() throws Exception {
        LogAuditReport report = analyze(SampleLogGenerator.generate(SampleLogGenerator.DEFAULT_DATE));

        LogAuditReport back = mapper.readValue(mapper.writeValueAsString(report), LogAuditReport.class);

        assertThat(back).isEqualTo(report);
    }

    @Test
    void bundleContainsAllFormatsAndValidEcsNdjson(@TempDir Path dir) throws Exception {
        LogAuditReport report = analyze(SampleLogGenerator.generate(SampleLogGenerator.DEFAULT_DATE));

        List<Path> files = new ReportBundleWriter(mapper).write(report, dir);

        assertThat(files).extracting(p -> p.getFileName().toString())
                .containsExactly("report.html", "report.md", "report.json", "records.csv", "records.ndjson");
        List<String> ndjson = Files.readAllLines(dir.resolve("records.ndjson"));
        assertThat(ndjson).hasSize(report.records().size());
        JsonNode first = mapper.readTree(ndjson.getFirst());
        assertThat(first.has("@timestamp")).isTrue();
        assertThat(first.get("labels.audit_report_id").asText()).isEqualTo(report.reportId());
        String markdown = Files.readString(dir.resolve("report.md"));
        assertThat(markdown).contains("## 6. Plano de acao (5W2H)").contains("F-01");
        JsonNode json = mapper.readTree(dir.resolve("report.json").toFile());
        assertThat(json.get("findings").get(0).get("riskScore").asInt()).isPositive();
        assertThat(json.get("records").get(0).has("success")).isFalse();
    }
}
