package com.coopshield.soc.observability.infrastructure.metrics;

import com.coopshield.soc.observability.domain.PipelineStage;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MicrometerPipelineMetricsRecorderTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerPipelineMetricsRecorder recorder = new MicrometerPipelineMetricsRecorder(registry);

    @Test
    void registersALastMessageGaugeForEveryStageStartingAtZero() {
        for (PipelineStage stage : PipelineStage.values()) {
            assertThat(registry.get(MicrometerPipelineMetricsRecorder.LAST_MESSAGE).tag("stage", stage.label()).gauge().value())
                    .isZero();
        }
    }

    @Test
    void countsPerStageAndInTheAggregateCounter() {
        Map<String, String> labels = Map.of("rule_id", "dr-003", "severity", "high", "mitre_tactic", "credential_access");
        recorder.recordMessage(PipelineStage.DETECTED, labels, Instant.ofEpochSecond(1_000));
        recorder.recordMessage(PipelineStage.DETECTED, labels, Instant.ofEpochSecond(2_000));

        assertThat(registry.get("coopshield.pipeline.detected").tags("rule_id", "dr-003", "severity", "high").counter().count())
                .isEqualTo(2.0);
        assertThat(registry.get(MicrometerPipelineMetricsRecorder.MESSAGES).tag("stage", "detected").counter().count())
                .isEqualTo(2.0);
        assertThat(registry.get(MicrometerPipelineMetricsRecorder.LAST_MESSAGE).tag("stage", "detected").gauge().value())
                .isEqualTo(2_000.0);
    }

    @Test
    void lastMessageGaugeNeverMovesBackwards() {
        recorder.recordMessage(PipelineStage.INGESTED, Map.of(), Instant.ofEpochSecond(5_000));
        recorder.recordMessage(PipelineStage.INGESTED, Map.of(), Instant.ofEpochSecond(4_000));

        assertThat(registry.get(MicrometerPipelineMetricsRecorder.LAST_MESSAGE).tag("stage", "ingested").gauge().value())
                .isEqualTo(5_000.0);
    }

    @Test
    void recordsRiskScoreDistributionBySeverity() {
        recorder.recordRiskScore("critical", 90);
        recorder.recordRiskScore("critical", 80);

        DistributionSummary summary = registry.get(MicrometerPipelineMetricsRecorder.RISK_SCORE).tag("severity", "critical").summary();
        assertThat(summary.count()).isEqualTo(2);
        assertThat(summary.mean()).isEqualTo(85.0);
        assertThat(summary.max()).isEqualTo(90.0);
    }
}
