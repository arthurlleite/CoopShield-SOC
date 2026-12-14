package com.coopshield.soc.logaudit.domain.model;

import java.time.Instant;

/**
 * Evidencia que sustenta um achado: aponta para a linha exata do log de
 * origem ({@code reference} = arquivo:linha), com um resumo legivel.
 */
public record Evidence(String reference, Instant timestamp, String summary) {

    public static Evidence of(LogRecord record) {
        return new Evidence(record.evidenceRef(), record.timestamp(), Evidence.describe(record));
    }

    static String describe(LogRecord r) {
        StringBuilder sb = new StringBuilder(r.action());
        if (r.userName() != null) {
            sb.append(" user=").append(r.userName());
        }
        if (r.targetUserName() != null) {
            sb.append(" target=").append(r.targetUserName());
        }
        if (r.sourceIp() != null) {
            sb.append(" src=").append(r.sourceIp());
            if (r.sourcePort() != null) {
                sb.append(':').append(r.sourcePort());
            }
        }
        if (r.sourceMac() != null) {
            sb.append(" mac=").append(r.sourceMac());
        }
        if (r.destinationIp() != null) {
            sb.append(" dst=").append(r.destinationIp());
            if (r.destinationPort() != null) {
                sb.append(':').append(r.destinationPort());
            }
        }
        if (r.transport() != null) {
            sb.append(" proto=").append(r.transport().toUpperCase());
        }
        if (r.vlanId() != null) {
            sb.append(" vlan=").append(r.vlanId());
        }
        if (r.bytesOut() != null) {
            sb.append(" bytes=").append(r.bytesOut());
        }
        if (r.geo() != null) {
            sb.append(" geo=").append(r.geo().label());
        }
        sb.append(" outcome=").append(r.outcome());
        return sb.toString();
    }
}
