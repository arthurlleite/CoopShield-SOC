package com.coopshield.soc.audit.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Um registro de auditoria e imutavel depois de criado: os detalhes sao
 * copiados e todos os campos sao obrigatorios.
 */
class AuditEventTest {

    @Test
    void factoryFillsIdentifierAndTimestamp() {
        Instant before = Instant.now();

        AuditEvent event = AuditEvent.of(AuditEventType.AUTHENTICATION_FAILURE, "synthetic-user-01",
                Map.of("reason", "invalid-credentials"));

        assertThat(event.eventId()).isNotNull();
        assertThat(event.timestamp()).isBetween(before, Instant.now());
        assertThat(event.eventType()).isEqualTo(AuditEventType.AUTHENTICATION_FAILURE);
        assertThat(event.details()).containsOnly(Map.entry("reason", "invalid-credentials"));
    }

    @Test
    void detailsAreCopiedAndImmutable() {
        Map<String, String> details = new HashMap<>();
        details.put("ip", "hash-01");
        AuditEvent event = new AuditEvent(UUID.randomUUID(), AuditEventType.LOGOUT, "synthetic-user-01",
                Instant.parse("2026-01-01T10:00:00Z"), details);
        details.put("extra", "value");

        assertThat(event.details()).containsOnlyKeys("ip");
        assertThatThrownBy(() -> event.details().put("x", "y"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsMissingFields() {
        Instant now = Instant.now();
        assertThatThrownBy(() -> new AuditEvent(null, AuditEventType.LOGOUT, "a", now, Map.of()))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("eventId");
        assertThatThrownBy(() -> new AuditEvent(UUID.randomUUID(), null, "a", now, Map.of()))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("eventType");
        assertThatThrownBy(() -> new AuditEvent(UUID.randomUUID(), AuditEventType.LOGOUT, null, now, Map.of()))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("actor");
        assertThatThrownBy(() -> new AuditEvent(UUID.randomUUID(), AuditEventType.LOGOUT, "a", null, Map.of()))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("timestamp");
        assertThatThrownBy(() -> new AuditEvent(UUID.randomUUID(), AuditEventType.LOGOUT, "a", now, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("details");
    }
}
