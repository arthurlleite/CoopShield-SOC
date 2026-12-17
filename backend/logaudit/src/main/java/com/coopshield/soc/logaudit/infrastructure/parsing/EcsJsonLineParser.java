package com.coopshield.soc.logaudit.infrastructure.parsing;

import com.coopshield.soc.logaudit.domain.model.GeoLocation;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;
import com.coopshield.soc.logaudit.domain.model.Outcome;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Locale;
import java.util.Set;

/**
 * JSON Lines com nomes de campo do Elastic Common Schema - o formato de
 * saida de Winlogbeat/Filebeat, de muitos IdPs/VPNs e de exportadores
 * NetFlow/IPFIX. Aceita chaves "achatadas" ({@code "source.ip"}) e objetos
 * aninhados ({@code {"source":{"ip":...}}}).
 */
final class EcsJsonLineParser {

    private static final Set<String> FLOW_MODULES = Set.of("netflow", "ipfix", "flow", "zeek");

    private final ObjectMapper mapper;

    EcsJsonLineParser(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    boolean supports(String line) {
        return line.startsWith("{");
    }

    LogRecord parse(String line, String sourceName, int lineNumber) {
        JsonNode node;
        try {
            node = mapper.readTree(line);
        } catch (JsonProcessingException e) {
            throw new LineParseException("JSON inválido");
        }
        if (node == null || !node.isObject()) {
            throw new LineParseException("JSON não é um objeto");
        }
        String timestamp = text(node, "@timestamp");
        String action = text(node, "event.action");
        if (timestamp == null || action == null) {
            throw new LineParseException("campos obrigatórios ausentes (@timestamp/event.action)");
        }
        String module = text(node, "event.module");
        LogSourceType type = module != null && FLOW_MODULES.contains(module.toLowerCase(Locale.ROOT))
                || (module == null && number(node, "source.bytes") != null)
                ? LogSourceType.NETWORK_FLOW : LogSourceType.AUTHENTICATION;

        Double lat = decimal(node, "source.geo.location.lat");
        Double lon = decimal(node, "source.geo.location.lon");
        String country = text(node, "source.geo.country_iso_code");
        String city = text(node, "source.geo.city_name");
        GeoLocation geo = country == null && city == null && lat == null ? null
                : new GeoLocation(country, city, lat, lon);

        Long vlan = number(node, "network.vlan.id");
        Long sport = number(node, "source.port");
        Long dport = number(node, "destination.port");
        return LogRecord.builder()
                .timestamp(Timestamps.parse(timestamp))
                .sourceName(sourceName)
                .lineNumber(lineNumber)
                .sourceType(type)
                .observerHost(text(node, "observer.hostname"))
                .action(action.toLowerCase(Locale.ROOT))
                .outcome(outcome(text(node, "event.outcome")))
                .userName(text(node, "user.name"))
                .userId(text(node, "user.id"))
                .targetUserName(text(node, "user.target.name"))
                .sessionId(text(node, "session.id"))
                .sourceIp(text(node, "source.ip"))
                .sourcePort(sport == null ? null : sport.intValue())
                .sourceMac(text(node, "source.mac"))
                .destinationIp(text(node, "destination.ip"))
                .destinationPort(dport == null ? null : dport.intValue())
                .transport(text(node, "network.transport"))
                .vlanId(vlan == null ? null : vlan.intValue())
                .bytesOut(number(node, "source.bytes"))
                .geo(geo)
                .hostName(text(node, "host.name"))
                .message(text(node, "message"))
                .build();
    }

    private static Outcome outcome(String value) {
        if (value == null) {
            return Outcome.UNKNOWN;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "success" -> Outcome.SUCCESS;
            case "failure" -> Outcome.FAILURE;
            default -> Outcome.UNKNOWN;
        };
    }

    private static JsonNode field(JsonNode node, String dottedKey) {
        JsonNode flat = node.get(dottedKey);
        if (flat != null) {
            return flat;
        }
        JsonNode current = node;
        for (String part : dottedKey.split("\\.")) {
            if (current == null) {
                return null;
            }
            current = current.get(part);
        }
        return current;
    }

    private static String text(JsonNode node, String key) {
        JsonNode value = field(node, key);
        return value == null || value.isNull() || value.isContainerNode() ? null : value.asText();
    }

    private static Long number(JsonNode node, String key) {
        JsonNode value = field(node, key);
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            return value.asLong();
        }
        String text = value.asText();
        return text.chars().allMatch(Character::isDigit) && !text.isEmpty() && text.length() < 19
                ? Long.parseLong(text) : null;
    }

    private static Double decimal(JsonNode node, String key) {
        JsonNode value = field(node, key);
        return value == null || !value.isNumber() ? null : value.asDouble();
    }
}
