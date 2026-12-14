package com.coopshield.soc.risk.infrastructure;

import com.coopshield.soc.risk.application.ActorRiskHistory;
import com.coopshield.soc.risk.application.RiskAssessmentPublisher;
import com.coopshield.soc.risk.application.RiskAssessmentRepository;
import com.coopshield.soc.risk.application.RiskEngine;
import com.coopshield.soc.risk.domain.RiskScoreCalculator;
import com.coopshield.soc.risk.infrastructure.kafka.RiskTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Composicao dos beans do modulo risk: liga o motor de risco as portas de
 * aplicacao e declara o topico que este modulo produz - ver
 * docs/adr/ADR-015-motor-de-risco.md.
 */
@Configuration
public class RiskConfiguration {

    @Bean
    public RiskScoreCalculator riskScoreCalculator() {
        return new RiskScoreCalculator();
    }

    @Bean
    public RiskEngine riskEngine(RiskScoreCalculator riskScoreCalculator, ActorRiskHistory actorRiskHistory,
                                  RiskAssessmentRepository riskAssessmentRepository,
                                  RiskAssessmentPublisher riskAssessmentPublisher) {
        return new RiskEngine(riskScoreCalculator, actorRiskHistory, riskAssessmentRepository, riskAssessmentPublisher);
    }

    @Bean
    public NewTopic riskScoresTopic() {
        return TopicBuilder.name(RiskTopics.RISK_SCORES).partitions(3).replicas(1).build();
    }
}
