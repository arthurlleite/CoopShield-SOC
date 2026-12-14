package com.coopshield.soc.observability.infrastructure.health;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.DescribeClusterOptions;
import org.apache.kafka.clients.admin.DescribeClusterResult;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.Node;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KafkaClusterHealthIndicatorTest {

    @Test
    void upWhenTheClusterAnswersWithNodes() {
        Admin admin = adminReturning(KafkaFuture.completedFuture(List.of(new Node(1, "kafka", 9092))));

        Health health = new KafkaClusterHealthIndicator(() -> admin, Duration.ofSeconds(1)).health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("nodes", 1);
        verify(admin).close();
    }

    @Test
    void downWhenTheClusterHasNoNodes() {
        Admin admin = adminReturning(KafkaFuture.completedFuture(List.of()));

        assertThat(new KafkaClusterHealthIndicator(() -> admin, Duration.ofSeconds(1)).health().getStatus())
                .isEqualTo(Status.DOWN);
    }

    @Test
    void downWhenTheBrokerIsUnreachable() {
        KafkaFuture<java.util.Collection<Node>> failed = new org.apache.kafka.common.internals.KafkaFutureImpl<>();
        ((org.apache.kafka.common.internals.KafkaFutureImpl<java.util.Collection<Node>>) failed)
                .completeExceptionally(new org.apache.kafka.common.errors.TimeoutException("timeout"));
        Admin admin = adminReturning(failed);

        Health health = new KafkaClusterHealthIndicator(() -> admin, Duration.ofSeconds(1)).health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        verify(admin).close();
    }

    private static Admin adminReturning(KafkaFuture<java.util.Collection<Node>> nodes) {
        Admin admin = mock(Admin.class);
        DescribeClusterResult result = mock(DescribeClusterResult.class);
        when(result.nodes()).thenReturn(nodes);
        when(admin.describeCluster(any(DescribeClusterOptions.class))).thenReturn(result);
        return admin;
    }
}
