package com.coopshield.soc.logaudit.infrastructure.parsing;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;
import com.coopshield.soc.logaudit.domain.model.Outcome;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Log do ISC dhcpd, que liga IP, MAC, hostname e VLAN:
 * <pre>
 * 2026-12-10T07:58:12.000-03:00 dhcp-01 dhcpd[812]: DHCPACK on 10.10.20.11 to 02:1a:2b:14:00:0b (WS-ATD-001) via eth1.20
 * 2026-12-10T07:58:11.000-03:00 dhcp-01 dhcpd[812]: DHCPDISCOVER from 02:1a:2b:14:00:0b (WS-ATD-001) via eth1.20
 * </pre>
 */
final class DhcpLogParser {

    private static final String MAC = "([0-9a-fA-F]{2}(?::[0-9a-fA-F]{2}){5})";
    private static final Pattern ACK = Pattern.compile(
            "^(\\S+)\\s+(\\S+)\\s+dhcpd\\[\\d+\\]:\\s+DHCPACK on (\\S+) to " + MAC + "(?: \\(([^)]+)\\))? via (\\S+).*$");
    private static final Pattern DISCOVER = Pattern.compile(
            "^(\\S+)\\s+(\\S+)\\s+dhcpd\\[\\d+\\]:\\s+DHCPDISCOVER from " + MAC + "(?: \\(([^)]+)\\))? via (\\S+).*$");

    boolean supports(String line) {
        return line.contains(" dhcpd[");
    }

    LogRecord parse(String line, String sourceName, int lineNumber) {
        Matcher ack = ACK.matcher(line);
        if (ack.matches()) {
            return base(ack.group(1), ack.group(2), sourceName, lineNumber)
                    .action(AnalysisContext.DHCP_ACK)
                    .outcome(Outcome.SUCCESS)
                    .sourceIp(ack.group(3))
                    .sourceMac(ack.group(4))
                    .hostName(ack.group(5))
                    .vlanId(FirewallLogParser.vlanOf(ack.group(6)))
                    .message("DHCPACK " + ack.group(3) + " via " + ack.group(6))
                    .build();
        }
        Matcher discover = DISCOVER.matcher(line);
        if (discover.matches()) {
            return base(discover.group(1), discover.group(2), sourceName, lineNumber)
                    .action("dhcp-discover")
                    .outcome(Outcome.UNKNOWN)
                    .sourceMac(discover.group(3))
                    .hostName(discover.group(4))
                    .vlanId(FirewallLogParser.vlanOf(discover.group(5)))
                    .message("DHCPDISCOVER via " + discover.group(5))
                    .build();
        }
        throw new LineParseException("mensagem dhcpd nao suportada");
    }

    private static LogRecord.Builder base(String ts, String host, String sourceName, int lineNumber) {
        return LogRecord.builder()
                .timestamp(Timestamps.parse(ts))
                .observerHost(host)
                .sourceName(sourceName)
                .lineNumber(lineNumber)
                .sourceType(LogSourceType.DHCP);
    }
}
