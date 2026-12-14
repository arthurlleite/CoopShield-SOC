package com.coopshield.soc.risk.application;

import com.coopshield.soc.risk.domain.RiskAssessment;

/**
 * Porta de saida para publicacao da pontuacao final no topico
 * {@code security.risk-scores}. O modulo de alerta (Fase 8) consumira esse
 * topico para criar o alerta persistente com a pontuacao ja calculada — ver
 * docs/adr/ADR-015-motor-de-risco.md.
 */
public interface RiskAssessmentPublisher {

    void publish(RiskAssessment assessment);
}
