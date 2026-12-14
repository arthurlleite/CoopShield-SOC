package com.coopshield.soc.observability.infrastructure.kafka;

import com.coopshield.soc.observability.application.PipelineObserver;
import com.coopshield.soc.observability.infrastructure.metrics.MicrometerPipelineMetricsRecorder;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class PipelineTopicsListenerTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final PipelineTopicsListener listener = new PipelineTopicsListener(
            new PipelineObserver(new MicrometerPipelineMetricsRecorder(registry), Clock.systemUTC()), new ObjectMapper());

    @Test
    void countsDetectionsByRuleSeverityAndTacticWithoutActorLabels() {
        listener.onMessage(record("security.detection-alerts", """
                {"matchId":"m-1","ruleId":"DR-003","ruleName":"Forca bruta","actorUserId":"u-1001",
                 "severity":"HIGH","mitreTactic":"Credential Access","correlationId":"c-1"}"""));

        var counter = registry.get("coopshield.pipeline.detected").counter();
        assertThat(counter.count()).isEqualTo(1.0);
        assertThat(counter.getId().getTags()).extracting("key")
                .containsExactlyInAnyOrder("rule_id", "severity", "mitre_tactic");
        assertThat(counter.getId().getTag("rule_id")).isEqualTo("dr-003");
    }

    @Test
    void recordsRiskScoresFromTheRiskTopic() {
        listener.onMessage(record("security.risk-scores", """
                {"assessmentId":"a-1","ruleId":"DR-001","severity":"CRITICAL","score":91}"""));

        assertThat(registry.get("coopshield.risk.score").tag("severity", "critical").summary().max()).isEqualTo(91.0);
    }

    @Test
    void countsNonJsonDeadLettersWithoutLoggingTheirContent(CapturedOutput output) {
        listener.onMessage(record("security.dead-letter", "cpf=123.456.789-09 not json"));

        assertThat(registry.get("coopshield.pipeline.dead_lettered").counter().count()).isEqualTo(1.0);
        assertThat(output.getAll()).doesNotContain("123.456.789-09");
    }

    @Test
    void ignoresUnknownTopics() {
        listener.onMessage(record("other.topic", "{}"));

        assertThat(registry.find("coopshield.pipeline.messages").counters()).isEmpty();
    }

    @Test
    void nonScalarFieldsBecomeUnknown() {
        listener.onMessage(record("security.normalized-events", """
                {"eventType":{"nested":true},"dataClassification":"RESTRICTED"}"""));

        var counter = registry.get("coopshield.pipeline.normalized").counter();
        assertThat(counter.getId().getTag("event_type")).isEqualTo("unknown");
        assertThat(counter.getId().getTag("data_classification")).isEqualTo("restricted");
    }

    private static ConsumerRecord<String, String> record(String topic, String value) {
        return new ConsumerRecord<>(topic, 0, 0L, "key", value);
    }
}
