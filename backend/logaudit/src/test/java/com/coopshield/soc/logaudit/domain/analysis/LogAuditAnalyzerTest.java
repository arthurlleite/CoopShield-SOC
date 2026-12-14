package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.KriStatus;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.domain.model.RiskLevel;
import com.coopshield.soc.logaudit.infrastructure.SyntheticGeoIpResolver;
import com.coopshield.soc.logaudit.infrastructure.parsing.MultiFormatLogReader;
import com.coopshield.soc.logaudit.infrastructure.sample.SampleLogGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regressao de ponta a ponta: o conjunto sintetico contem uma intrusao
 * completa e cada um dos 14 detectores precisa reconhecer a sua parte, com
 * relatorio coerente (ordenacao, matriz, KRIs, plano de acao, linha do tempo).
 */
class LogAuditAnalyzerTest {

    private static final Instant GENERATED_AT = Instant.parse("2026-12-11T12:00:00Z");
    private static LogAuditReport report;

    @BeforeAll
    static void analyzeSample() {
        MultiFormatLogReader reader = new MultiFormatLogReader(new ObjectMapper());
        LogAuditAnalyzer analyzer = new LogAuditAnalyzer(AnalysisSettings.defaults(), new SyntheticGeoIpResolver());
        report = analyzer.analyze(reader.read(SampleLogGenerator.generate(SampleLogGenerator.DEFAULT_DATE)),
                "teste", "junit", "TEST", GENERATED_AT);
    }

    @Test
    void everyDetectorRecognizesItsPartOfTheIntrusion() {
        Set<String> detectors = report.findings().stream().map(AuditFinding::detectorId).collect(Collectors.toSet());
        Set<String> all = LogAuditAnalyzer.defaultDetectors().stream().map(Detector::id).collect(Collectors.toSet());
        assertThat(detectors).containsExactlyInAnyOrderElementsOf(all);
    }

    @Test
    void compromisedAccountAndExfiltrationAreCritical() {
        assertThat(report.findings()).anySatisfy(f -> {
            assertThat(f.detectorId()).isEqualTo("LA-001");
            assertThat(f.affectedUsers()).contains(SampleLogGenerator.COMPROMISED_USER);
            assertThat(f.riskLevel()).isEqualTo(RiskLevel.CRITICAL);
        });
        assertThat(report.findings()).anySatisfy(f -> {
            assertThat(f.detectorId()).isEqualTo("LA-013");
            assertThat(f.affectedIps()).contains("10.10.10.20", SampleLogGenerator.ATTACKER_IP);
            assertThat(f.description()).contains("Amsterdam");
        });
        assertThat(report.overallRiskLevel()).isEqualTo(RiskLevel.CRITICAL);
    }

    @Test
    void findingsAreRankedByRiskAndNumberedInOrder() {
        List<AuditFinding> findings = report.findings();
        for (int i = 1; i < findings.size(); i++) {
            assertThat(findings.get(i - 1).riskScore()).isGreaterThanOrEqualTo(findings.get(i).riskScore());
        }
        assertThat(findings.getFirst().id()).isEqualTo("F-01");
        assertThat(findings.getLast().id()).isEqualTo(String.format("F-%02d", findings.size()));
    }

    @Test
    void riskMatrixAccountsForEveryFinding() {
        int total = report.riskMatrix().stream().flatMap(List::stream).mapToInt(Integer::intValue).sum();
        assertThat(total).isEqualTo(report.findings().size());
    }

    @Test
    void actionPlanHasOneItemPerFindingWithSlaFromRiskLevel() {
        assertThat(report.actionPlan()).hasSameSizeAs(report.findings());
        LocalDate reportDate = LocalDate.of(2026, 12, 11);
        report.actionPlan().forEach(item -> {
            int days = switch (item.priority()) {
                case CRITICAL -> 1;
                case HIGH -> 7;
                case MEDIUM -> 30;
                case LOW -> 90;
            };
            assertThat(item.when()).isEqualTo(reportDate.plusDays(days));
            assertThat(item.who()).isNotBlank();
        });
    }

    @Test
    void krisReflectTheIncident() {
        assertThat(report.kris()).hasSize(10);
        assertThat(report.kris()).filteredOn(k -> k.id().equals("KRI-03"))
                .singleElement().satisfies(k -> assertThat(k.status()).isEqualTo(KriStatus.RED));
        assertThat(report.kris()).filteredOn(k -> k.id().equals("KRI-09"))
                .singleElement().satisfies(k -> assertThat(k.value()).isLessThan(100.0));
    }

    @Test
    void userActivityAnswersWhoWhenAndFromWhere() {
        assertThat(report.userActivity()).filteredOn(u -> u.userName().equals(SampleLogGenerator.COMPROMISED_USER))
                .singleElement().satisfies(u -> {
                    assertThat(u.failedLogins()).isGreaterThanOrEqualTo(14);
                    assertThat(u.sourceIps()).contains(SampleLogGenerator.ATTACKER_IP);
                    assertThat(u.macAddresses()).contains(SampleLogGenerator.ATTACKER_VPN_MAC);
                    assertThat(u.locations()).anyMatch(l -> l.contains("Amsterdam"));
                    assertThat(u.findingCount()).isGreaterThan(0);
                });
    }

    @Test
    void timelineIsChronologicalAndCoversTheKillChain() {
        for (int i = 1; i < report.timeline().size(); i++) {
            assertThat(report.timeline().get(i - 1).timestamp()).isBeforeOrEqualTo(report.timeline().get(i).timestamp());
        }
        assertThat(report.timeline().stream().map(t -> t.killChainPhase()).distinct().count()).isGreaterThanOrEqualTo(5);
    }

    @Test
    void sampleIsDeterministicExceptForTheReportId() {
        MultiFormatLogReader reader = new MultiFormatLogReader(new ObjectMapper());
        LogAuditAnalyzer analyzer = new LogAuditAnalyzer(AnalysisSettings.defaults(), new SyntheticGeoIpResolver());
        LogAuditReport again = analyzer.analyze(reader.read(SampleLogGenerator.generate(SampleLogGenerator.DEFAULT_DATE)),
                "teste", "junit", "TEST", GENERATED_AT);
        assertThat(again.findings()).isEqualTo(report.findings());
        assertThat(again.kris()).isEqualTo(report.kris());
    }

    @Test
    void cleanDatasetProducesNoFindingsAndLowRisk() {
        LogAuditAnalyzer analyzer = new LogAuditAnalyzer(AnalysisSettings.defaults(), new SyntheticGeoIpResolver());
        LogAuditReport clean = analyzer.analyze(new MultiFormatLogReader(new ObjectMapper()).read(List.of(
                        new com.coopshield.soc.logaudit.application.LogSource("auth.jsonl",
                                "{\"@timestamp\":\"2026-12-10T09:00:00-03:00\",\"event.action\":\"user-login\","
                                        + "\"event.outcome\":\"success\",\"user.name\":\"ana\",\"source.ip\":\"10.0.0.5\"}"))),
                "limpo", "junit", "TEST", GENERATED_AT);
        assertThat(clean.findings()).isEmpty();
        assertThat(clean.overallRiskScore()).isZero();
        assertThat(clean.overallRiskLevel()).isEqualTo(RiskLevel.LOW);
    }
}
