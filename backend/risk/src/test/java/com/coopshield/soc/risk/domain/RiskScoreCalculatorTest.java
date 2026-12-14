package com.coopshield.soc.risk.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RiskScoreCalculatorTest {

    private final RiskScoreCalculator calculator = new RiskScoreCalculator();

    private RiskInput input(String severity, String mitreTactic, int observedValue, int threshold) {
        return new RiskInput(
                UUID.randomUUID(), "RULE-999", "Regra de teste", "actor-001", observedValue, threshold,
                List.of(UUID.randomUUID().toString()), severity, mitreTactic, "T0000 - Tecnica de teste",
                "playbook-de-teste", UUID.randomUUID().toString(),
                Instant.parse("2026-08-24T10:00:00Z"));
    }

    @Test
    void lowSeverityUnknownTacticNoVolumeNoRecurrenceProducesMinimalScore() {
        RiskAssessment assessment = calculator.calculate(input("LOW", "Unknown Tactic", 1, 1), 0);

        assertThat(assessment.score()).isEqualTo(15); // 10 (LOW) + 5 (default tactic) + 0 + 0
        assertThat(assessment.factors()).hasSize(4);
        assertThat(assessment.factors())
                .extracting(RiskFactor::name)
                .containsExactly("SEVERITY", "MITRE_TACTIC", "VOLUME_EXCEEDANCE", "ACTOR_RECURRENCE");
    }

    @ParameterizedTest
    @CsvSource({
            "LOW,10",
            "MEDIUM,25",
            "HIGH,45",
            "CRITICAL,70"
    })
    void severityFactorMatchesDocumentedWeights(String severity, int expectedPoints) {
        RiskAssessment assessment = calculator.calculate(input(severity, "Unknown Tactic", 1, 1), 0);

        RiskFactor severityFactor = factorNamed(assessment, "SEVERITY");
        assertThat(severityFactor.points()).isEqualTo(expectedPoints);
    }

    @ParameterizedTest
    @CsvSource({
            "Exfiltration,15",
            "Privilege Escalation,15",
            "Credential Access,12",
            "Persistence,10",
            "Initial Access,8",
            "Collection,8",
            "Discovery,5",
            "Some Future Tactic,5"
    })
    void mitreTacticFactorMatchesDocumentedWeights(String mitreTactic, int expectedPoints) {
        RiskAssessment assessment = calculator.calculate(input("LOW", mitreTactic, 1, 1), 0);

        RiskFactor mitreFactor = factorNamed(assessment, "MITRE_TACTIC");
        assertThat(mitreFactor.points()).isEqualTo(expectedPoints);
    }

    @Test
    void volumeExceedanceIsZeroWhenObservedValueDoesNotExceedThreshold() {
        RiskAssessment assessment = calculator.calculate(input("LOW", "Discovery", 4, 4), 0);

        assertThat(factorNamed(assessment, "VOLUME_EXCEEDANCE").points()).isZero();
    }

    @Test
    void volumeExceedanceIsZeroWhenThresholdIsNotPositive() {
        RiskAssessment assessment = calculator.calculate(input("LOW", "Discovery", 5, 0), 0);

        assertThat(factorNamed(assessment, "VOLUME_EXCEEDANCE").points()).isZero();
    }

    @Test
    void volumeExceedanceGrowsWithExcessButIsCappedAtFifteen() {
        RiskAssessment moderate = calculator.calculate(input("LOW", "Discovery", 6, 4), 0);
        assertThat(factorNamed(moderate, "VOLUME_EXCEEDANCE").points()).isEqualTo(6); // excess 2 * 3

        RiskAssessment extreme = calculator.calculate(input("LOW", "Discovery", 20, 4), 0);
        assertThat(factorNamed(extreme, "VOLUME_EXCEEDANCE").points()).isEqualTo(15); // capped
    }

    @Test
    void actorRecurrenceGrowsWithPriorMatchesButIsCappedAtFifteen() {
        assertThat(factorNamed(calculator.calculate(input("LOW", "Discovery", 1, 1), 0), "ACTOR_RECURRENCE").points())
                .isZero();
        assertThat(factorNamed(calculator.calculate(input("LOW", "Discovery", 1, 1), 1), "ACTOR_RECURRENCE").points())
                .isEqualTo(5);
        assertThat(factorNamed(calculator.calculate(input("LOW", "Discovery", 1, 1), 10), "ACTOR_RECURRENCE").points())
                .isEqualTo(15); // capped
    }

    @Test
    void finalScoreIsClampedAtOneHundredEvenWhenAllFactorsAreMaximal() {
        RiskAssessment assessment = calculator.calculate(input("CRITICAL", "Exfiltration", 50, 1), 10);

        assertThat(assessment.score()).isEqualTo(100);
    }

    @Test
    void assessmentPreservesInputIdentifiers() {
        RiskInput riskInput = input("HIGH", "Credential Access", 5, 4);
        RiskAssessment assessment = calculator.calculate(riskInput, 0);

        assertThat(assessment.matchId()).isEqualTo(riskInput.matchId());
        assertThat(assessment.ruleId()).isEqualTo(riskInput.ruleId());
        assertThat(assessment.ruleName()).isEqualTo(riskInput.ruleName());
        assertThat(assessment.actorUserId()).isEqualTo(riskInput.actorUserId());
        assertThat(assessment.correlationId()).isEqualTo(riskInput.correlationId());
        assertThat(assessment.severity()).isEqualTo(riskInput.severity());
        assertThat(assessment.mitreTactic()).isEqualTo(riskInput.mitreTactic());
        assertThat(assessment.mitreTechnique()).isEqualTo(riskInput.mitreTechnique());
        assertThat(assessment.recommendedPlaybook()).isEqualTo(riskInput.recommendedPlaybook());
        assertThat(assessment.evidenceEventIds()).isEqualTo(riskInput.evidenceEventIds());
        assertThat(assessment.detectedAt()).isEqualTo(riskInput.detectedAt());
    }

    private RiskFactor factorNamed(RiskAssessment assessment, String name) {
        return assessment.factors().stream()
                .filter(factor -> factor.name().equals(name))
                .findFirst()
                .orElseThrow();
    }
}
