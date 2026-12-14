package com.coopshield.soc.logaudit.infrastructure.report;

import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.util.List;

import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.csv;

/**
 * Planilha de evidencias: um registro normalizado por linha, com data,
 * horario, local, pessoa, ID, IP/porta de origem e destino, MAC, protocolo,
 * VLAN, bytes e a referencia arquivo:linha para rastrear ate o log original.
 */
public final class CsvRecordExporter {

    private static final java.time.format.DateTimeFormatter HOUR = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final List<String> HEADER = List.of("data", "hora", "fuso", "fonte", "linha", "tipo_log",
            "equipamento", "acao", "resultado", "usuario", "id_usuario", "usuario_alvo", "sessao", "ip_origem",
            "porta_origem", "mac_origem", "host_origem", "ip_destino", "porta_destino", "protocolo", "flags_tcp",
            "vlan", "bytes_enviados", "pais", "cidade", "latitude", "longitude", "mensagem");

    public String export(LogAuditReport report) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(String.join(",", HEADER)).append("\r\n");
        java.time.ZoneId zone = java.time.ZoneId.of(report.timezone());
        for (LogRecord r : report.records()) {
            java.time.ZonedDateTime local = r.timestamp().atZone(zone);
            List<Object> row = List.of(
                    local.toLocalDate().toString(), HOUR.format(local), report.timezone(),
                    r.sourceName(), r.lineNumber(), r.sourceType().name(), nullable(r.observerHost()), r.action(),
                    r.outcome().name(), nullable(r.userName()), nullable(r.userId()), nullable(r.targetUserName()),
                    nullable(r.sessionId()), nullable(r.sourceIp()), nullable(r.sourcePort()), nullable(r.sourceMac()),
                    nullable(r.hostName()), nullable(r.destinationIp()), nullable(r.destinationPort()),
                    r.transport() == null ? "" : r.transport().toUpperCase(), nullable(r.tcpFlags()),
                    nullable(r.vlanId()), nullable(r.bytesOut()),
                    r.geo() == null ? "" : nullable(r.geo().countryIso()),
                    r.geo() == null ? "" : nullable(r.geo().city()),
                    r.geo() == null ? "" : nullable(r.geo().latitude()),
                    r.geo() == null ? "" : nullable(r.geo().longitude()),
                    nullable(r.message()));
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(csv(row.get(i)));
            }
            sb.append("\r\n");
        }
        return sb.toString();
    }

    private static Object nullable(Object value) {
        return value == null ? "" : value;
    }
}
