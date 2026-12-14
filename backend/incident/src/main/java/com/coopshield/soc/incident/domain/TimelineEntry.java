package com.coopshield.soc.incident.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Entrada imutavel da linha do tempo. Entradas automaticas descrevem a acao
 * do sistema; entradas {@code NOTE} carregam o texto do analista.
 */
public record TimelineEntry(UUID entryId, TimelineEntryType type, String actor, Instant at, String message) {

    public TimelineEntry {
        Objects.requireNonNull(entryId, "entryId must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(at, "at must not be null");
        Objects.requireNonNull(message, "message must not be null");
    }

    public static TimelineEntry of(TimelineEntryType type, String actor, Instant at, String message) {
        return new TimelineEntry(UUID.randomUUID(), type, actor, at, message);
    }
}
