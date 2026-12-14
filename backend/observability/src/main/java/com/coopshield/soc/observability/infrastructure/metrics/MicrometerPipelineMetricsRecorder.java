package com.coopshield.soc.observability.infrastructure.metrics;

import com.coopshield.soc.observability.application.PipelineMetricsRecorder;
import com.coopshield.soc.observability.domain.PipelineStage;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Implementacao Micrometer das metricas do pipeline. Cada etapa tem seu
 * proprio nome de metrica ({@code coopshield.pipeline.<etapa>}) porque o
 * registro Prometheus exige o mesmo conjunto de rotulos para um mesmo nome;
 * {@code coopshield.pipeline.messages} soma todas as etapas com o rotulo
 * {@code stage}, para o painel geral. O gauge
 * {@code coopshield.pipeline.last.message} guarda o instante (epoch, em
 * segundos) da ultima mensagem de cada etapa e alimenta o alerta de pipeline
 * parado.
 */
public class MicrometerPipelineMetricsRecorder implements PipelineMetricsRecorder {

    static final String MESSAGES = "coopshield.pipeline.messages";
    static final String STAGE_PREFIX = "coopshield.pipeline.";
    static final String LAST_MESSAGE = "coopshield.pipeline.last.message";
    static final String RISK_SCORE = "coopshield.risk.score";

    private final MeterRegistry registry;
    private final Map<PipelineStage, AtomicLong> lastMessageEpochSeconds = new EnumMap<>(PipelineStage.class);

    public MicrometerPipelineMetricsRecorder(MeterRegistry registry) {
        this.registry = registry;
        for (PipelineStage stage : PipelineStage.values()) {
            AtomicLong lastSeen = new AtomicLong();
            lastMessageEpochSeconds.put(stage, lastSeen);
            Gauge.builder(LAST_MESSAGE, lastSeen, AtomicLong::get)
                    .description("Instante (epoch, segundos) da ultima mensagem observada na etapa; 0 = nenhuma ainda")
                    .baseUnit("seconds")
                    .tag("stage", stage.label())
                    .register(registry);
        }
    }

    @Override
    public void recordMessage(PipelineStage stage, Map<String, String> labels, Instant observedAt) {
        Counter.builder(MESSAGES)
                .description("Mensagens observadas nos topicos de seguranca, por etapa do pipeline")
                .tag("stage", stage.label())
                .register(registry)
                .increment();

        Tags tags = Tags.empty();
        for (Map.Entry<String, String> label : labels.entrySet()) {
            tags = tags.and(label.getKey(), label.getValue());
        }
        Counter.builder(STAGE_PREFIX + stage.label())
                .description("Mensagens observadas na etapa " + stage.label() + " (" + stage.topic() + ")")
                .tags(tags)
                .register(registry)
                .increment();

        lastMessageEpochSeconds.get(stage).accumulateAndGet(observedAt.getEpochSecond(), Math::max);
    }

    @Override
    public void recordRiskScore(String severity, int score) {
        DistributionSummary.builder(RISK_SCORE)
                .description("Distribuicao das pontuacoes de risco (0-100) calculadas pelo motor de risco")
                .tag("severity", severity)
                .serviceLevelObjectives(25, 50, 70, 85, 100)
                .register(registry)
                .record(score);
    }
}
