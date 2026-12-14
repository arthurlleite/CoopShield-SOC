package com.coopshield.soc.observability.infrastructure.health;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.DescribeClusterOptions;
import org.apache.kafka.common.Node;
import org.springframework.boot.actuate.health.AbstractHealthIndicator;
import org.springframework.boot.actuate.health.Health;

import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Health check do Kafka (o Spring Boot nao traz um). Consulta o cluster com
 * timeout curto e reporta DOWN se o broker nao responder ou nao houver nos.
 * Entra no grupo {@code readiness}: sem Kafka a aplicacao nao consegue
 * ingerir nem detectar, entao nao deve receber trafego — mas continua
 * "viva" (liveness), para o orquestrador nao reinicia-la a toa enquanto o
 * broker volta.
 */
public class KafkaClusterHealthIndicator extends AbstractHealthIndicator {

    private final Supplier<Admin> adminFactory;
    private final Duration timeout;

    public KafkaClusterHealthIndicator(Supplier<Admin> adminFactory, Duration timeout) {
        super("Kafka health check failed");
        this.adminFactory = adminFactory;
        this.timeout = timeout;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) throws Exception {
        try (Admin admin = adminFactory.get()) {
            DescribeClusterOptions options = new DescribeClusterOptions().timeoutMs((int) timeout.toMillis());
            Collection<Node> nodes = admin.describeCluster(options).nodes().get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (nodes.isEmpty()) {
                builder.down().withDetail("nodes", 0);
            } else {
                builder.up().withDetail("nodes", nodes.size());
            }
        }
    }
}
