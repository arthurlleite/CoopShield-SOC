package com.coopshield.soc.logaudit.infrastructure.scheduling;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.logaudit.application.LogAuditReportRepository;
import com.coopshield.soc.logaudit.application.LogAuditService;
import com.coopshield.soc.logaudit.application.LogSource;
import com.coopshield.soc.logaudit.domain.analysis.AnalysisSettings;
import com.coopshield.soc.logaudit.domain.analysis.LogAuditAnalyzer;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.infrastructure.LogAuditProperties;
import com.coopshield.soc.logaudit.infrastructure.SyntheticGeoIpResolver;
import com.coopshield.soc.logaudit.infrastructure.parsing.MultiFormatLogReader;
import com.coopshield.soc.logaudit.infrastructure.report.ReportBundleWriter;
import com.coopshield.soc.logaudit.infrastructure.sample.SampleLogGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ScheduledLogAuditJobTest {

    @TempDir
    Path root;

    @Test
    void auditsInboxWritesBundleAndArchivesInputs() throws Exception {
        Path inbox = root.resolve("inbox");
        Files.createDirectories(inbox);
        for (LogSource source : SampleLogGenerator.generate(SampleLogGenerator.DEFAULT_DATE)) {
            Files.writeString(inbox.resolve(source.name()), source.content());
        }
        Files.writeString(inbox.resolve("ignorado.bin"), "binario");
        ScheduledLogAuditJob job = job(inbox);

        LogAuditReport report = job.runOnce();

        assertThat(report).isNotNull();
        assertThat(report.trigger()).isEqualTo(LogAuditService.TRIGGER_SCHEDULED);
        assertThat(report.sources()).hasSize(5);
        try (Stream<Path> outputs = Files.walk(root.resolve("outbox"))) {
            assertThat(outputs.map(p -> p.getFileName().toString()))
                    .contains("report.html", "report.md", "report.json", "records.csv", "records.ndjson");
        }
        try (Stream<Path> remaining = Files.list(inbox)) {
            assertThat(remaining.map(p -> p.getFileName().toString())).containsExactly("ignorado.bin");
        }
        assertThat(job.runOnce()).as("nada novo para auditar").isNull();
    }

    private ScheduledLogAuditJob job(Path inbox) {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        LogAuditService service = new LogAuditService(new MultiFormatLogReader(mapper),
                new LogAuditAnalyzer(AnalysisSettings.defaults(), new SyntheticGeoIpResolver()),
                mock(LogAuditReportRepository.class), mock(AuditPort.class), Clock.systemUTC(), 10_000_000);
        LogAuditProperties properties = new LogAuditProperties(null, new LogAuditProperties.Schedule(true,
                "0 0 6 * * *", inbox.toString(), root.resolve("outbox").toString(), root.resolve("archive").toString()));
        return new ScheduledLogAuditJob(service, new ReportBundleWriter(mapper), properties);
    }
}
