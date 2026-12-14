package com.coopshield.soc.logaudit.application;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.audit.domain.AuditEventType;
import com.coopshield.soc.logaudit.domain.analysis.AnalysisSettings;
import com.coopshield.soc.logaudit.domain.analysis.LogAuditAnalyzer;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.infrastructure.SyntheticGeoIpResolver;
import com.coopshield.soc.logaudit.infrastructure.parsing.MultiFormatLogReader;
import com.coopshield.soc.logaudit.infrastructure.sample.SampleLogGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class LogAuditServiceTest {

    private final LogAuditReportRepository repository = mock(LogAuditReportRepository.class);
    private final AuditPort auditPort = mock(AuditPort.class);
    private final LogAuditService service = new LogAuditService(new MultiFormatLogReader(new ObjectMapper()),
            new LogAuditAnalyzer(AnalysisSettings.defaults(), new SyntheticGeoIpResolver()), repository, auditPort,
            Clock.fixed(Instant.parse("2026-12-11T12:00:00Z"), ZoneOffset.UTC), 5_000_000);

    @Test
    void generatesPersistsAndAuditsTheAuditItself() {
        LogAuditReport report = service.generate(SampleLogGenerator.generate(SampleLogGenerator.DEFAULT_DATE),
                "Auditoria", "synthetic-auditor-01", LogAuditService.TRIGGER_SAMPLE);

        verify(repository).save(report);
        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPort).record(event.capture());
        assertThat(event.getValue().eventType()).isEqualTo(AuditEventType.LOG_AUDIT_REPORT_GENERATED);
        assertThat(event.getValue().actor()).isEqualTo("synthetic-auditor-01");
        assertThat(event.getValue().details()).containsEntry("reportId", report.reportId())
                .containsEntry("overallRiskLevel", "CRITICAL");
        assertThat(report.generatedAt()).isEqualTo(Instant.parse("2026-12-11T12:00:00Z"));
    }

    @Test
    void rejectsEmptyOrOversizedRequestsWithoutSideEffects() {
        assertThatThrownBy(() -> service.generate(List.of(), "t", "u", "API"))
                .isInstanceOf(InvalidLogAuditRequestException.class);
        assertThatThrownBy(() -> service.generate(List.of(new LogSource("a.log", "")), "t", "u", "API"))
                .isInstanceOf(InvalidLogAuditRequestException.class);
        assertThatThrownBy(() -> service.generate(List.of(new LogSource("a.log", "x".repeat(5_000_001))), "t", "u",
                "API")).isInstanceOf(InvalidLogAuditRequestException.class);
        verifyNoInteractions(repository, auditPort);
    }
}
