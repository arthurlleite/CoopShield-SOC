package com.coopshield.soc.logaudit.infrastructure.mongo;

import com.coopshield.soc.logaudit.application.LogAuditReportRepository;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;

@Component
public class MongoLogAuditReportRepository implements LogAuditReportRepository {

    private final SpringDataLogAuditReportMongoRepository springDataRepository;
    private final ObjectMapper objectMapper;

    public MongoLogAuditReportRepository(SpringDataLogAuditReportMongoRepository springDataRepository,
                                         ObjectMapper objectMapper) {
        this.springDataRepository = springDataRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void save(LogAuditReport report) {
        try {
            springDataRepository.save(new LogAuditReportDocument(report.reportId(), report.generatedAt(),
                    report.title(), report.generatedBy(), report.trigger(), report.overallRiskLevel().name(),
                    report.overallRiskScore(), report.findings().size(), objectMapper.writeValueAsString(report)));
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Optional<LogAuditReport> findById(String reportId) {
        return springDataRepository.findById(reportId).map(this::toDomain);
    }

    @Override
    public List<LogAuditReport> findRecent(int limit) {
        return springDataRepository.findAllByOrderByGeneratedAtDesc(PageRequest.of(0, limit)).stream()
                .map(this::toDomain).toList();
    }

    private LogAuditReport toDomain(LogAuditReportDocument document) {
        try {
            return objectMapper.readValue(document.getPayload(), LogAuditReport.class);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }
}
