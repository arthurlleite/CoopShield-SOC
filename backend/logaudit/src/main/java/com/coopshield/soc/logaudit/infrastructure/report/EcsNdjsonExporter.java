package com.coopshield.soc.logaudit.infrastructure.report;

import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.UncheckedIOException;

/**
 * Exporta os registros normalizados como NDJSON no Elastic Common Schema
 * (ECS), prontos para {@code _bulk} no Elasticsearch/OpenSearch ou para
 * ingestao no Wazuh/Splunk - a auditoria nao fica presa a esta ferramenta.
 * Cada evento leva {@code labels.audit_report_id} para correlacao.
 */
public final class EcsNdjsonExporter {

    private final ObjectMapper mapper;

    public EcsNdjsonExporter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String export(LogAuditReport report) {
        StringBuilder sb = new StringBuilder();
        for (LogRecord r : report.records()) {
            ObjectNode doc = mapper.createObjectNode();
            doc.put("@timestamp", r.timestamp().toString());
            doc.put("ecs.version", "8.11.0");
            put(doc, "event.module", r.sourceType().name().toLowerCase());
            put(doc, "event.action", r.action());
            put(doc, "event.outcome", r.outcome().name().toLowerCase());
            put(doc, "observer.hostname", r.observerHost());
            put(doc, "user.name", r.userName());
            put(doc, "user.id", r.userId());
            put(doc, "user.target.name", r.targetUserName());
            put(doc, "session.id", r.sessionId());
            put(doc, "source.ip", r.sourceIp());
            put(doc, "source.port", r.sourcePort());
            put(doc, "source.mac", r.sourceMac() == null ? null : r.sourceMac().toUpperCase().replace(':', '-'));
            put(doc, "source.bytes", r.bytesOut());
            put(doc, "host.name", r.hostName());
            put(doc, "destination.ip", r.destinationIp());
            put(doc, "destination.port", r.destinationPort());
            put(doc, "network.transport", r.transport());
            put(doc, "network.vlan.id", r.vlanId() == null ? null : String.valueOf(r.vlanId()));
            if (r.geo() != null) {
                put(doc, "source.geo.country_iso_code", r.geo().countryIso());
                put(doc, "source.geo.city_name", r.geo().city());
                if (r.geo().hasCoordinates()) {
                    doc.put("source.geo.location.lat", r.geo().latitude());
                    doc.put("source.geo.location.lon", r.geo().longitude());
                }
            }
            put(doc, "log.file.path", r.sourceName());
            doc.put("log.origin.file.line", r.lineNumber());
            put(doc, "message", r.message());
            doc.put("labels.audit_report_id", report.reportId());
            try {
                sb.append(mapper.writeValueAsString(doc)).append('\n');
            } catch (JsonProcessingException e) {
                throw new UncheckedIOException(e);
            }
        }
        return sb.toString();
    }

    private static void put(ObjectNode doc, String key, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof Integer i) {
            doc.put(key, i);
        } else if (value instanceof Long l) {
            doc.put(key, l);
        } else {
            doc.put(key, String.valueOf(value));
        }
    }
}
