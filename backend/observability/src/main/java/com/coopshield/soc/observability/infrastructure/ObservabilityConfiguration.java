package com.coopshield.soc.observability.infrastructure;

import com.coopshield.soc.observability.application.PipelineMetricsRecorder;
import com.coopshield.soc.observability.application.PipelineObserver;
import com.coopshield.soc.observability.infrastructure.health.KafkaClusterHealthIndicator;
import com.coopshield.soc.observability.infrastructure.kafka.PipelineTopicsListener;
import com.coopshield.soc.observability.infrastructure.metrics.MicrometerPipelineMetricsRecorder;
import com.coopshield.soc.observability.infrastructure.web.CorrelationIdFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.admin.Admin;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.kafka.core.KafkaAdmin;

import java.time.Clock;
import java.time.Duration;

/**
 * Composicao do modulo observability (Fase 11, ver
 * docs/adr/ADR-019-observabilidade.md): correlation ID nas requisicoes,
 * health check do Kafka para o grupo readiness e metricas do pipeline de
 * seguranca a partir dos topicos Kafka.
 */
@Configuration
public class ObservabilityConfiguration {

    /**
     * Antes da cadeia do Spring Security, para que ate respostas 401/403
     * levem o cabecalho e os logs da autenticacao tenham o ID.
     */
    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> registration = new FilterRegistrationBean<>(new CorrelationIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        registration.addUrlPatterns("/*");
        return registration;
    }

    /** O nome do bean define o componente {@code kafka} em /actuator/health. */
    @Bean("kafkaHealthIndicator")
    public KafkaClusterHealthIndicator kafkaHealthIndicator(KafkaAdmin kafkaAdmin) {
        return new KafkaClusterHealthIndicator(
                () -> Admin.create(kafkaAdmin.getConfigurationProperties()), Duration.ofSeconds(3));
    }

    @Bean
    public PipelineMetricsRecorder pipelineMetricsRecorder(MeterRegistry meterRegistry) {
        return new MicrometerPipelineMetricsRecorder(meterRegistry);
    }

    @Bean
    public PipelineObserver pipelineObserver(PipelineMetricsRecorder pipelineMetricsRecorder) {
        return new PipelineObserver(pipelineMetricsRecorder, Clock.systemUTC());
    }

    @Bean
    @ConditionalOnProperty(prefix = "coopshield.observability.pipeline-metrics", name = "enabled",
            havingValue = "true", matchIfMissing = true)
    public PipelineTopicsListener pipelineTopicsListener(PipelineObserver pipelineObserver, ObjectMapper objectMapper) {
        return new PipelineTopicsListener(pipelineObserver, objectMapper);
    }
}
