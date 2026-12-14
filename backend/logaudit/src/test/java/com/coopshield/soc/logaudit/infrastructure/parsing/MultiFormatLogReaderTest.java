package com.coopshield.soc.logaudit.infrastructure.parsing;

import com.coopshield.soc.logaudit.application.LogSource;
import com.coopshield.soc.logaudit.domain.model.AuditDataset;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;
import com.coopshield.soc.logaudit.domain.model.Outcome;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MultiFormatLogReaderTest {

    private final MultiFormatLogReader reader = new MultiFormatLogReader(new ObjectMapper());

    private AuditDataset read(String name, String content) {
        return reader.read(List.of(new LogSource(name, content)));
    }

    @Test
    void parsesNetfilterLineExtractingSourceMacVlanPortsAndFlags() {
        AuditDataset dataset = read("fw.log", "2026-12-10T02:10:03.120-03:00 fw-core-01 kernel: [FW-ACCEPT] "
                + "IN=eth1.30 OUT=eth1.10 MAC=02:1a:2b:01:00:02:02:99:00:00:0b:ad:08:00 SRC=10.10.30.15 "
                + "DST=10.10.10.20 LEN=60 TOS=0x00 PREC=0x00 TTL=64 ID=1 DF PROTO=TCP SPT=50000 DPT=445 "
                + "WINDOW=64240 RES=0x00 SYN URGP=0");

        LogRecord r = dataset.records().getFirst();
        assertThat(r.sourceType()).isEqualTo(LogSourceType.FIREWALL);
        assertThat(r.timestamp()).isEqualTo(Instant.parse("2026-12-10T05:10:03.120Z"));
        assertThat(r.observerHost()).isEqualTo("fw-core-01");
        assertThat(r.action()).isEqualTo("connection-allowed");
        assertThat(r.outcome()).isEqualTo(Outcome.SUCCESS);
        assertThat(r.sourceMac()).isEqualTo("02:99:00:00:0b:ad");
        assertThat(r.vlanId()).isEqualTo(30);
        assertThat(r.sourceIp()).isEqualTo("10.10.30.15");
        assertThat(r.sourcePort()).isEqualTo(50000);
        assertThat(r.destinationIp()).isEqualTo("10.10.10.20");
        assertThat(r.destinationPort()).isEqualTo(445);
        assertThat(r.transport()).isEqualTo("tcp");
        assertThat(r.tcpFlags()).isEqualTo("SYN");
        assertThat(r.lineNumber()).isEqualTo(1);
    }

    @Test
    void parsesDhcpAckLinkingIpMacHostnameAndVlan() {
        LogRecord r = read("dhcp.log", "2026-12-10T07:58:12.000-03:00 dhcp-01 dhcpd[812]: DHCPACK on 10.10.20.11 "
                + "to 02:1A:2B:14:00:0B (WS-ATD-001) via eth1.20").records().getFirst();
        assertThat(r.sourceType()).isEqualTo(LogSourceType.DHCP);
        assertThat(r.sourceIp()).isEqualTo("10.10.20.11");
        assertThat(r.sourceMac()).isEqualTo("02:1a:2b:14:00:0b");
        assertThat(r.hostName()).isEqualTo("WS-ATD-001");
        assertThat(r.vlanId()).isEqualTo(20);
    }

    @Test
    void parsesEcsJsonWithFlatAndNestedKeys() {
        AuditDataset dataset = read("auth.jsonl", String.join("\n",
                "{\"@timestamp\":\"2026-12-10T02:31:40Z\",\"event.module\":\"vpn\",\"event.action\":\"user-login\","
                        + "\"event.outcome\":\"success\",\"user.name\":\"ana\",\"user.id\":\"u-1\","
                        + "\"source.ip\":\"203.0.113.66\",\"source.port\":4444,\"source.mac\":\"02:77:AA:00:66:01\"}",
                "{\"@timestamp\":\"2026-12-10T03:12:00Z\",\"event\":{\"module\":\"netflow\",\"action\":\"network-flow\"},"
                        + "\"source\":{\"ip\":\"10.10.10.20\",\"bytes\":1048576,\"geo\":{\"country_iso_code\":\"BR\"}},"
                        + "\"destination\":{\"ip\":\"203.0.113.66\",\"port\":443}}"));

        assertThat(dataset.records()).hasSize(2);
        LogRecord login = dataset.records().getFirst();
        assertThat(login.sourceType()).isEqualTo(LogSourceType.AUTHENTICATION);
        assertThat(login.userId()).isEqualTo("u-1");
        assertThat(login.sourcePort()).isEqualTo(4444);
        assertThat(login.sourceMac()).isEqualTo("02:77:aa:00:66:01");
        LogRecord flow = dataset.records().get(1);
        assertThat(flow.sourceType()).isEqualTo(LogSourceType.NETWORK_FLOW);
        assertThat(flow.bytesOut()).isEqualTo(1_048_576L);
        assertThat(flow.destinationPort()).isEqualTo(443);
        assertThat(flow.geo().countryIso()).isEqualTo("BR");
    }

    @Test
    void readsAssetInventory() {
        AuditDataset dataset = read("cmdb.csv", "asset_id,hostname,mac,ip,vlan,owner,criticality\n"
                + "AST-1,DC-01,02:1A:2B:0A:00:0A,10.10.10.10,10,Infra,5\n");
        assertThat(dataset.assets()).singleElement().satisfies(a -> {
            assertThat(a.mac()).isEqualTo("02:1a:2b:0a:00:0a");
            assertThat(a.criticality()).isEqualTo(5);
        });
        assertThat(dataset.records()).isEmpty();
    }

    @Test
    void badLinesBecomeParseErrorsWithoutAbortingOrLeakingContent() {
        AuditDataset dataset = read("mixed.log", String.join("\n",
                "# comentario ignorado",
                "",
                "2026-12-10T02:14:00.000-03:00 fw-edge-01 kernel: [FW-DROP] IN=eth0 OUT=eth1.50 SRC=203.0.113.66 DST=172.16.5",
                "2026-12-10T02:14:00 fw-edge-01 kernel: [FW-DROP] SRC=1.2.3.4 DST=5.6.7.8 PROTO=TCP",
                "{nao e json senha=supersecreta",
                "linha qualquer sem formato",
                "{\"@timestamp\":\"2026-12-10T09:00:00-03:00\",\"event.action\":\"user-login\",\"user.name\":\"ok\"}"));

        assertThat(dataset.records()).hasSize(1);
        assertThat(dataset.parseErrors()).hasSize(4);
        assertThat(dataset.parseErrors()).extracting(e -> e.reason())
                .anyMatch(r -> r.contains("truncada"))
                .anyMatch(r -> r.contains("fuso"))
                .anyMatch(r -> r.contains("JSON"))
                .anyMatch(r -> r.contains("formato"));
        assertThat(dataset.parseErrors()).allSatisfy(e -> assertThat(e.reason()).doesNotContain("supersecreta"));
        assertThat(dataset.sources()).singleElement().satisfies(s -> {
            assertThat(s.totalLines()).isEqualTo(5);
            assertThat(s.parsedRecords()).isEqualTo(1);
            assertThat(s.parseErrors()).isEqualTo(4);
        });
    }

    @Test
    void sourceMacExtractionHandlesShortOrMissingField() {
        assertThat(FirewallLogParser.sourceMac(null)).isNull();
        assertThat(FirewallLogParser.sourceMac("02:1a:2b")).isNull();
        assertThat(FirewallLogParser.vlanOf("eth0")).isNull();
        assertThat(FirewallLogParser.vlanOf("bond0.99")).isEqualTo(99);
    }
}
