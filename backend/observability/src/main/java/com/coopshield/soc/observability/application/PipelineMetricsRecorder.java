package com.coopshield.soc.observability.application;

import com.coopshield.soc.observability.domain.PipelineStage;

import java.time.Instant;
import java.util.Map;

/**
 * Porta de saida para registrar metricas do pipeline. A implementacao
 * concreta (Micrometer) fica na infraestrutura; a aplicacao nao conhece o
 * backend de metricas.
 */
public interface PipelineMetricsRecorder {

    /** Conta uma mensagem observada na etapa, com rotulos ja sanitizados. */
    void recordMessage(PipelineStage stage, Map<String, String> labels, Instant observedAt);

    /** Registra uma pontuacao de risco (0-100) para a distribuicao por severidade. */
    void recordRiskScore(String severity, int score);
}
