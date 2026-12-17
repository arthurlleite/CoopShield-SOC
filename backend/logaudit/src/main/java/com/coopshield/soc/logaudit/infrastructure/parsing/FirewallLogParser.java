package com.coopshield.soc.logaudit.infrastructure.parsing;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Ipv4;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;
import com.coopshield.soc.logaudit.domain.model.Outcome;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Log de firewall netfilter/iptables encaminhado por syslog, ex.:
 * <pre>
 * 2026-12-10T02:10:03.120-03:00 fw-edge-01 kernel: [FW-DROP] IN=eth0 OUT=eth1.50
 *   MAC=02:1a:2b:50:00:01:02:00:5e:00:00:01:08:00 SRC=203.0.113.66 DST=172.16.50.20 LEN=60
 *   TOS=0x00 PREC=0x00 TTL=49 ID=54321 DF PROTO=TCP SPT=40112 DPT=23 WINDOW=64240 RES=0x00 SYN URGP=0
 * </pre>
 * O campo {@code MAC=} do netfilter e o cabecalho Ethernet: 6 bytes de destino,
 * 6 de origem e 2 de EtherType - o MAC de origem sao os bytes 7 a 12. A VLAN
 * vem da subinterface 802.1Q de entrada ({@code IN=eth1.20} -> VLAN 20).
 */
final class FirewallLogParser {

    private static final Pattern LINE = Pattern.compile("^(\\S+)\\s+(\\S+)\\s+kernel:\\s+\\[([^\\]]+)\\]\\s+(.*)$");
    private static final Set<String> TCP_FLAGS = Set.of("SYN", "ACK", "FIN", "RST", "PSH", "URG");

    boolean supports(String line) {
        return line.contains(" kernel: [");
    }

    LogRecord parse(String line, String sourceName, int lineNumber) {
        Matcher m = LINE.matcher(line);
        if (!m.matches()) {
            throw new LineParseException("cabecalho syslog/netfilter inválido");
        }
        String tag = m.group(3).toUpperCase(Locale.ROOT);
        Map<String, String> fields = new HashMap<>();
        List<String> flags = new ArrayList<>();
        for (String token : m.group(4).trim().split("\\s+")) {
            int eq = token.indexOf('=');
            if (eq > 0) {
                fields.put(token.substring(0, eq), token.substring(eq + 1));
            } else if (TCP_FLAGS.contains(token)) {
                flags.add(token);
            }
        }
        String src = fields.get("SRC");
        String dst = fields.get("DST");
        String proto = fields.get("PROTO");
        if (src == null || dst == null || proto == null || proto.isBlank()) {
            throw new LineParseException("campos obrigatórios ausentes (SRC/DST/PROTO) - linha truncada?");
        }
        if (!Ipv4.isValid(src) || !Ipv4.isValid(dst)) {
            throw new LineParseException("endereço IP inválido");
        }
        boolean allowed = tag.contains("ACCEPT") || tag.contains("ALLOW") || tag.contains("PASS");
        boolean denied = tag.contains("DROP") || tag.contains("BLOCK") || tag.contains("REJECT") || tag.contains("DENY");
        if (allowed == denied) {
            throw new LineParseException("ação do firewall não reconhecida no prefixo");
        }
        String in = fields.getOrDefault("IN", "");
        return LogRecord.builder()
                .timestamp(Timestamps.parse(m.group(1)))
                .observerHost(m.group(2))
                .sourceName(sourceName)
                .lineNumber(lineNumber)
                .sourceType(LogSourceType.FIREWALL)
                .action(allowed ? AnalysisContext.CONNECTION_ALLOWED : AnalysisContext.CONNECTION_DENIED)
                .outcome(allowed ? Outcome.SUCCESS : Outcome.FAILURE)
                .sourceIp(src)
                .destinationIp(dst)
                .sourcePort(integer(fields.get("SPT")))
                .destinationPort(integer(fields.get("DPT")))
                .transport(proto)
                .tcpFlags(flags.isEmpty() ? null : String.join(",", flags))
                .sourceMac(sourceMac(fields.get("MAC")))
                .vlanId(vlanOf(in))
                .message("[" + m.group(3) + "] " + in + " -> " + fields.getOrDefault("OUT", ""))
                .build();
    }

    static String sourceMac(String macField) {
        if (macField == null || macField.isBlank()) {
            return null;
        }
        String[] bytes = macField.split(":");
        if (bytes.length < 12) {
            return null;
        }
        return String.join(":", java.util.Arrays.copyOfRange(bytes, 6, 12)).toLowerCase(Locale.ROOT);
    }

    static Integer vlanOf(String iface) {
        int dot = iface.lastIndexOf('.');
        if (dot < 0 || dot == iface.length() - 1) {
            return null;
        }
        return integer(iface.substring(dot + 1));
    }

    private static Integer integer(String value) {
        if (value == null || value.isEmpty() || !value.chars().allMatch(Character::isDigit) || value.length() > 9) {
            return null;
        }
        return Integer.parseInt(value);
    }
}
