package com.coopshield.soc.observability.application;

import com.coopshield.soc.observability.domain.MetricLabels;
import com.coopshield.soc.observability.domain.PipelineStage;

import java.time.Clock;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Caso de uso de observacao do pipeline: recebe os campos ja extraidos de
 * uma mensagem de um topico de seguranca e registra as metricas
 * correspondentes. Nunca lanca excecao por causa do conteudo da mensagem —
 * observabilidade nao pode derrubar nem atrasar o fluxo de negocio.
 */
public class PipelineObserver {

    private final PipelineMetricsRecorder recorder;
    private final Clock clock;

    public PipelineObserver(PipelineMetricsRecorder recorder, Clock clock) {
        this.recorder = recorder;
        this.clock = clock;
    }

    public void observe(PipelineStage stage, Map<String, String> fields, OptionalInt riskScore) {
        Map<String, String> labels = MetricLabels.of(stage, fields);
        recorder.recordMessage(stage, labels, clock.instant());
        if (stage == PipelineStage.RISK_SCORED && riskScore.isPresent()) {
            int score = Math.clamp(riskScore.getAsInt(), 0, 100);
            recorder.recordRiskScore(labels.getOrDefault("severity", MetricLabels.UNKNOWN), score);
        }
    }
}
