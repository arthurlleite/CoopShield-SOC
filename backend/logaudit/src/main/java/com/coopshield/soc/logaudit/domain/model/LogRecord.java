package com.coopshield.soc.logaudit.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Registro de log normalizado, independente do formato de origem. Os nomes
 * seguem o Elastic Common Schema (ECS) para que a exportacao NDJSON possa ser
 * ingerida diretamente por Elastic/OpenSearch/Wazuh. Campos ausentes no log de
 * origem ficam {@code null} - nunca sao inventados.
 *
 * @param timestamp       {@code @timestamp}
 * @param sourceName      {@code log.file.path} - arquivo/fonte lida
 * @param lineNumber      linha do arquivo de origem (rastreabilidade da evidencia)
 * @param sourceType      {@code event.module}
 * @param observerHost    {@code observer.hostname} - equipamento que gerou o log
 * @param action          {@code event.action} (ex.: user-login, connection-denied)
 * @param outcome         {@code event.outcome}
 * @param userName        {@code user.name}
 * @param userId          {@code user.id}
 * @param targetUserName  {@code user.target.name} - alvo de uma acao administrativa
 * @param sessionId       identificador de sessao (VPN/IdP)
 * @param sourceIp        {@code source.ip}
 * @param sourcePort      {@code source.port}
 * @param sourceMac       {@code source.mac} (formato 02:00:00:00:00:00, minusculo)
 * @param destinationIp   {@code destination.ip}
 * @param destinationPort {@code destination.port}
 * @param transport       {@code network.transport} (tcp, udp, icmp)
 * @param tcpFlags        flags TCP observadas (ex.: SYN)
 * @param vlanId          {@code network.vlan.id}
 * @param bytesOut        {@code source.bytes} - bytes enviados pela origem
 * @param geo             {@code source.geo.*} - pode ser preenchido por enriquecimento
 * @param hostName        {@code host.name} - hostname do dispositivo do usuario (DHCP/VPN host-check)
 * @param message         resumo legivel do evento
 */
public record LogRecord(
        Instant timestamp,
        String sourceName,
        int lineNumber,
        LogSourceType sourceType,
        String observerHost,
        String action,
        Outcome outcome,
        String userName,
        String userId,
        String targetUserName,
        String sessionId,
        String sourceIp,
        Integer sourcePort,
        String sourceMac,
        String destinationIp,
        Integer destinationPort,
        String transport,
        String tcpFlags,
        Integer vlanId,
        Long bytesOut,
        GeoLocation geo,
        String hostName,
        String message
) {

    public LogRecord {
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        Objects.requireNonNull(sourceName, "sourceName must not be null");
        Objects.requireNonNull(sourceType, "sourceType must not be null");
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Copia este registro com a geolocalizacao informada (enriquecimento). */
    public LogRecord withGeo(GeoLocation newGeo) {
        return toBuilder().geo(newGeo).build();
    }

    public Builder toBuilder() {
        return new Builder()
                .timestamp(timestamp).sourceName(sourceName).lineNumber(lineNumber).sourceType(sourceType)
                .observerHost(observerHost).action(action).outcome(outcome).userName(userName).userId(userId)
                .targetUserName(targetUserName).sessionId(sessionId).sourceIp(sourceIp).sourcePort(sourcePort)
                .sourceMac(sourceMac).destinationIp(destinationIp).destinationPort(destinationPort)
                .transport(transport).tcpFlags(tcpFlags).vlanId(vlanId).bytesOut(bytesOut).geo(geo)
                .hostName(hostName).message(message);
    }

    /** Referencia curta e estavel a evidencia: {@code arquivo:linha}. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String evidenceRef() {
        return sourceName + ":" + lineNumber;
    }

    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isSuccess() {
        return outcome == Outcome.SUCCESS;
    }

    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isFailure() {
        return outcome == Outcome.FAILURE;
    }

    public static final class Builder {
        private Instant timestamp;
        private String sourceName;
        private int lineNumber;
        private LogSourceType sourceType;
        private String observerHost;
        private String action;
        private Outcome outcome = Outcome.UNKNOWN;
        private String userName;
        private String userId;
        private String targetUserName;
        private String sessionId;
        private String sourceIp;
        private Integer sourcePort;
        private String sourceMac;
        private String destinationIp;
        private Integer destinationPort;
        private String transport;
        private String tcpFlags;
        private Integer vlanId;
        private Long bytesOut;
        private GeoLocation geo;
        private String hostName;
        private String message;

        private Builder() {
        }

        public Builder timestamp(Instant value) { this.timestamp = value; return this; }
        public Builder sourceName(String value) { this.sourceName = value; return this; }
        public Builder lineNumber(int value) { this.lineNumber = value; return this; }
        public Builder sourceType(LogSourceType value) { this.sourceType = value; return this; }
        public Builder observerHost(String value) { this.observerHost = value; return this; }
        public Builder action(String value) { this.action = value; return this; }
        public Builder outcome(Outcome value) { this.outcome = value; return this; }
        public Builder userName(String value) { this.userName = value; return this; }
        public Builder userId(String value) { this.userId = value; return this; }
        public Builder targetUserName(String value) { this.targetUserName = value; return this; }
        public Builder sessionId(String value) { this.sessionId = value; return this; }
        public Builder sourceIp(String value) { this.sourceIp = value; return this; }
        public Builder sourcePort(Integer value) { this.sourcePort = value; return this; }
        public Builder sourceMac(String value) { this.sourceMac = value == null ? null : value.toLowerCase(); return this; }
        public Builder destinationIp(String value) { this.destinationIp = value; return this; }
        public Builder destinationPort(Integer value) { this.destinationPort = value; return this; }
        public Builder transport(String value) { this.transport = value == null ? null : value.toLowerCase(); return this; }
        public Builder tcpFlags(String value) { this.tcpFlags = value; return this; }
        public Builder vlanId(Integer value) { this.vlanId = value; return this; }
        public Builder bytesOut(Long value) { this.bytesOut = value; return this; }
        public Builder geo(GeoLocation value) { this.geo = value; return this; }
        public Builder hostName(String value) { this.hostName = value; return this; }
        public Builder message(String value) { this.message = value; return this; }

        public LogRecord build() {
            return new LogRecord(timestamp, sourceName, lineNumber, sourceType, observerHost, action, outcome,
                    userName, userId, targetUserName, sessionId, sourceIp, sourcePort, sourceMac, destinationIp,
                    destinationPort, transport, tcpFlags, vlanId, bytesOut, geo, hostName, message);
        }
    }
}
