package com.coopshield.soc.logaudit.infrastructure.parsing;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

/**
 * Timestamps aceitos: RFC 3339 / ISO-8601 com offset (padrao do rsyslog
 * "RSYSLOG_FileFormat" e do ECS). Timestamps sem fuso sao rejeitados de
 * proposito: sem fuso nao ha como correlacionar fontes (ISO 27002 8.17).
 */
final class Timestamps {

    private Timestamps() {
    }

    static Instant parse(String value) {
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException | NullPointerException e) {
            throw new LineParseException("timestamp inválido ou sem fuso horário");
        }
    }
}
