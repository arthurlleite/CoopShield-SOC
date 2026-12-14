package com.coopshield.soc.observability.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MetricLabelsTest {

    @Test
    void keepsOnlyTheFieldsAllowedForTheStageInSnakeCase() {
        Map<String, String> labels = MetricLabels.of(PipelineStage.DETECTED, Map.of(
                "ruleId", "DR-003",
                "severity", "HIGH",
                "mitreTactic", "Credential Access",
                "actorUserId", "u-1001",
                "correlationId", "4f1c2a64-0000-4000-8000-000000000000"));

        assertThat(labels).containsExactly(
                Map.entry("rule_id", "dr-003"),
                Map.entry("severity", "high"),
                Map.entry("mitre_tactic", "credential_access"));
    }

    @Test
    void missingFieldsBecomeUnknown() {
        assertThat(MetricLabels.of(PipelineStage.NORMALIZED, Map.of()))
                .containsExactly(Map.entry("event_type", "unknown"), Map.entry("data_classification", "unknown"));
    }

    @Test
    void deadLetterHasNoLabels() {
        assertThat(MetricLabels.of(PipelineStage.DEAD_LETTERED, Map.of("eventType", "LOGIN"))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"LOGIN_FAILURE,login_failure", "  Restricted ,restricted", "simulator.v1,simulator.v1"})
    void normalizesSafeValues(String raw, String expected) {
        assertThat(MetricLabels.sanitize(raw)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"joao@example.com", "123.456.789-09", "{\"a\":1}", "x\ny", "valor/com/barra"})
    void rejectsFreeOrSensitiveLookingValues(String raw) {
        assertThat(MetricLabels.sanitize(raw)).isEqualTo(MetricLabels.UNKNOWN);
    }

    @Test
    void rejectsValuesLongerThanTheLimit() {
        assertThat(MetricLabels.sanitize("a".repeat(MetricLabels.MAX_LENGTH))).hasSize(MetricLabels.MAX_LENGTH);
        assertThat(MetricLabels.sanitize("a".repeat(MetricLabels.MAX_LENGTH + 1))).isEqualTo(MetricLabels.UNKNOWN);
    }

    @Test
    void everyStageMapsBackFromItsTopic() {
        for (PipelineStage stage : PipelineStage.values()) {
            assertThat(PipelineStage.fromTopic(stage.topic())).contains(stage);
        }
        assertThat(PipelineStage.fromTopic("other.topic")).isEmpty();
    }
}
