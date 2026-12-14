package com.coopshield.soc.observability.application;

import com.coopshield.soc.observability.domain.PipelineStage;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import static org.assertj.core.api.Assertions.assertThat;

class PipelineObserverTest {

    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");

    private final RecordingRecorder recorder = new RecordingRecorder();
    private final PipelineObserver observer = new PipelineObserver(recorder, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void recordsMessageWithSanitizedLabelsAndObservationTime() {
        observer.observe(PipelineStage.INGESTED, Map.of("source", "simulator", "eventType", "LOGIN_SUCCESS"), OptionalInt.empty());

        assertThat(recorder.messages).containsExactly(
                new Message(PipelineStage.INGESTED, Map.of("source", "simulator", "event_type", "login_success"), NOW));
        assertThat(recorder.scores).isEmpty();
    }

    @Test
    void recordsRiskScoreOnlyForTheRiskStage() {
        observer.observe(PipelineStage.RISK_SCORED, Map.of("ruleId", "DR-001", "severity", "CRITICAL"), OptionalInt.of(92));
        observer.observe(PipelineStage.DETECTED, Map.of("severity", "HIGH"), OptionalInt.of(70));

        assertThat(recorder.scores).containsExactly("critical=92");
        assertThat(recorder.messages).hasSize(2);
    }

    @Test
    void clampsOutOfRangeScores() {
        observer.observe(PipelineStage.RISK_SCORED, Map.of("severity", "LOW"), OptionalInt.of(140));
        observer.observe(PipelineStage.RISK_SCORED, Map.of("severity", "LOW"), OptionalInt.of(-3));

        assertThat(recorder.scores).containsExactly("low=100", "low=0");
    }

    private record Message(PipelineStage stage, Map<String, String> labels, Instant observedAt) {
    }

    private static final class RecordingRecorder implements PipelineMetricsRecorder {
        final List<Message> messages = new ArrayList<>();
        final List<String> scores = new ArrayList<>();

        @Override
        public void recordMessage(PipelineStage stage, Map<String, String> labels, Instant observedAt) {
            messages.add(new Message(stage, labels, observedAt));
        }

        @Override
        public void recordRiskScore(String severity, int score) {
            scores.add(severity + "=" + score);
        }
    }
}
