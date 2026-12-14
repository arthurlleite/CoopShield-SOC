package com.coopshield.soc.logaudit.infrastructure;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.logaudit.application.LogAuditReportRepository;
import com.coopshield.soc.logaudit.application.LogAuditService;
import com.coopshield.soc.logaudit.application.LogDatasetReader;
import com.coopshield.soc.logaudit.domain.analysis.AnalysisSettings;
import com.coopshield.soc.logaudit.domain.analysis.GeoIpResolver;
import com.coopshield.soc.logaudit.domain.analysis.LogAuditAnalyzer;
import com.coopshield.soc.logaudit.infrastructure.parsing.MultiFormatLogReader;
import com.coopshield.soc.logaudit.infrastructure.report.CsvRecordExporter;
import com.coopshield.soc.logaudit.infrastructure.report.EcsNdjsonExporter;
import com.coopshield.soc.logaudit.infrastructure.report.HtmlReportRenderer;
import com.coopshield.soc.logaudit.infrastructure.report.MarkdownReportRenderer;
import com.coopshield.soc.logaudit.infrastructure.report.ReportBundleWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Composicao dos beans da auditoria automatizada de logs - ver
 * docs/adr/ADR-016-auditoria-automatizada-de-logs.md.
 */
@Configuration
@EnableConfigurationProperties(LogAuditProperties.class)
public class LogAuditConfiguration {

    @Bean
    public AnalysisSettings logAuditAnalysisSettings() {
        return AnalysisSettings.defaults();
    }

    @Bean
    public GeoIpResolver logAuditGeoIpResolver() {
        return new SyntheticGeoIpResolver();
    }

    @Bean
    public LogAuditAnalyzer logAuditAnalyzer(AnalysisSettings settings, GeoIpResolver geoIpResolver) {
        return new LogAuditAnalyzer(settings, geoIpResolver);
    }

    @Bean
    public LogDatasetReader logDatasetReader(ObjectMapper objectMapper) {
        return new MultiFormatLogReader(objectMapper);
    }

    @Bean
    public LogAuditService logAuditService(LogDatasetReader reader, LogAuditAnalyzer analyzer,
                                           LogAuditReportRepository repository, AuditPort auditPort,
                                           LogAuditProperties properties) {
        return new LogAuditService(reader, analyzer, repository, auditPort, Clock.systemUTC(),
                properties.maxTotalChars());
    }

    @Bean
    public HtmlReportRenderer htmlReportRenderer() {
        return new HtmlReportRenderer();
    }

    @Bean
    public MarkdownReportRenderer markdownReportRenderer() {
        return new MarkdownReportRenderer();
    }

    @Bean
    public CsvRecordExporter csvRecordExporter() {
        return new CsvRecordExporter();
    }

    @Bean
    public EcsNdjsonExporter ecsNdjsonExporter(ObjectMapper objectMapper) {
        return new EcsNdjsonExporter(objectMapper);
    }

    @Bean
    public ReportBundleWriter reportBundleWriter(ObjectMapper objectMapper) {
        return new ReportBundleWriter(objectMapper);
    }
}
