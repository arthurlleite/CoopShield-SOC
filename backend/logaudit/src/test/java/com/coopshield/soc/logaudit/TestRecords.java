package com.coopshield.soc.logaudit;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.AnalysisSettings;
import com.coopshield.soc.logaudit.domain.model.Asset;
import com.coopshield.soc.logaudit.domain.model.AuditDataset;
import com.coopshield.soc.logaudit.domain.model.GeoLocation;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;
import com.coopshield.soc.logaudit.domain.model.Outcome;
import com.coopshield.soc.logaudit.domain.model.SourceSummary;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fabrica de registros para testes de detector: cada teste monta exatamente
 * o cenario que quer provar, sem depender do gerador de amostras.
 */
public final class TestRecords {

    /** Quinta-feira, 10/12/2026 10:00 em Sao Paulo (dentro do horario comercial). */
    public static final Instant BUSINESS = Instant.parse("2026-12-10T13:00:00Z");
    /** Mesma data, 02:00 em Sao Paulo (fora do horario). */
    public static final Instant NIGHT = Instant.parse("2026-12-10T05:00:00Z");

    private static final AtomicInteger LINE = new AtomicInteger();

    private TestRecords() {
    }

    public static LogRecord.Builder base(LogSourceType type, String action, Outcome outcome, Instant at) {
        return LogRecord.builder().timestamp(at).sourceName("test.log").lineNumber(LINE.incrementAndGet())
                .sourceType(type).action(action).outcome(outcome);
    }

    public static LogRecord login(String user, String ip, Outcome outcome, Instant at) {
        return base(LogSourceType.AUTHENTICATION, AnalysisContext.LOGIN, outcome, at).userName(user).sourceIp(ip)
                .build();
    }

    public static LogRecord login(String user, String ip, Outcome outcome, Instant at, GeoLocation geo) {
        return base(LogSourceType.AUTHENTICATION, AnalysisContext.LOGIN, outcome, at).userName(user).sourceIp(ip)
                .geo(geo).build();
    }

    public static LogRecord firewall(String action, String src, String mac, Integer vlan, String dst, int port,
                                     Instant at) {
        return base(LogSourceType.FIREWALL, action, AnalysisContext.CONNECTION_ALLOWED.equals(action)
                ? Outcome.SUCCESS : Outcome.FAILURE, at).sourceIp(src).sourceMac(mac).vlanId(vlan).destinationIp(dst)
                .destinationPort(port).transport("tcp").build();
    }

    public static LogRecord flow(String src, String dst, long bytes, Instant at) {
        return base(LogSourceType.NETWORK_FLOW, AnalysisContext.NETWORK_FLOW, Outcome.SUCCESS, at).sourceIp(src)
                .destinationIp(dst).destinationPort(443).transport("tcp").bytesOut(bytes).build();
    }

    public static AnalysisContext context(List<LogRecord> records) {
        return context(records, List.of());
    }

    public static AnalysisContext context(List<LogRecord> records, List<Asset> assets) {
        AuditDataset dataset = new AuditDataset(records, assets,
                List.of(new SourceSummary("test.log", "test", records.size(), records.size(), 0)), List.of());
        return new AnalysisContext(dataset, AnalysisSettings.defaults());
    }
}
