package com.coopshield.soc.logaudit.infrastructure.parsing;

import com.coopshield.soc.logaudit.application.LogDatasetReader;
import com.coopshield.soc.logaudit.application.LogSource;
import com.coopshield.soc.logaudit.domain.model.Asset;
import com.coopshield.soc.logaudit.domain.model.AuditDataset;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.ParseError;
import com.coopshield.soc.logaudit.domain.model.SourceSummary;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Leitor multi-formato: detecta o formato LINHA A LINHA (um mesmo arquivo
 * pode misturar fontes, como num syslog central) e nunca aborta a auditoria
 * por causa de uma linha ruim - ela vira {@link ParseError} e alimenta o KRI
 * de integridade da coleta.
 *
 * <p>Linhas vazias e comentarios ({@code #}) sao ignorados e nao contam como
 * linhas de log.
 */
public final class MultiFormatLogReader implements LogDatasetReader {

    /** Linhas acima deste tamanho sao rejeitadas (protecao contra entrada abusiva). */
    static final int MAX_LINE_LENGTH = 16 * 1024;

    private final FirewallLogParser firewall = new FirewallLogParser();
    private final DhcpLogParser dhcp = new DhcpLogParser();
    private final EcsJsonLineParser json;
    private final AssetInventoryCsvParser inventory = new AssetInventoryCsvParser();

    public MultiFormatLogReader(ObjectMapper mapper) {
        this.json = new EcsJsonLineParser(mapper);
    }

    @Override
    public AuditDataset read(List<LogSource> sources) {
        List<LogRecord> records = new ArrayList<>();
        List<Asset> assets = new ArrayList<>();
        List<SourceSummary> summaries = new ArrayList<>();
        List<ParseError> errors = new ArrayList<>();
        for (LogSource source : sources) {
            String[] lines = source.content().split("\\r?\\n");
            String firstLine = firstMeaningfulLine(lines);
            if (inventory.isInventory(source.name(), firstLine)) {
                summaries.add(readInventory(source.name(), lines, assets, errors));
            } else {
                summaries.add(readLog(source.name(), lines, records, errors));
            }
        }
        return new AuditDataset(records, assets, summaries, errors);
    }

    private SourceSummary readLog(String name, String[] lines, List<LogRecord> records, List<ParseError> errors) {
        int total = 0;
        int parsed = 0;
        int failed = 0;
        Map<String, Integer> formats = new LinkedHashMap<>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            total++;
            int lineNumber = i + 1;
            try {
                if (line.length() > MAX_LINE_LENGTH) {
                    throw new LineParseException("linha acima de " + MAX_LINE_LENGTH + " caracteres");
                }
                LogRecord record;
                if (json.supports(line)) {
                    record = json.parse(line, name, lineNumber);
                    formats.merge("ECS JSON Lines", 1, Integer::sum);
                } else if (firewall.supports(line)) {
                    record = firewall.parse(line, name, lineNumber);
                    formats.merge("netfilter/iptables (syslog)", 1, Integer::sum);
                } else if (dhcp.supports(line)) {
                    record = dhcp.parse(line, name, lineNumber);
                    formats.merge("ISC dhcpd (syslog)", 1, Integer::sum);
                } else {
                    throw new LineParseException("formato nao reconhecido");
                }
                records.add(record);
                parsed++;
            } catch (LineParseException e) {
                failed++;
                errors.add(new ParseError(name, lineNumber, e.getMessage(), line.length()));
            }
        }
        String detected = formats.isEmpty() ? "desconhecido" : String.join(" + ", formats.keySet());
        return new SourceSummary(name, detected, total, parsed, failed);
    }

    private SourceSummary readInventory(String name, String[] lines, List<Asset> assets, List<ParseError> errors) {
        int total = 0;
        int parsed = 0;
        int failed = 0;
        boolean headerSkipped = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (!headerSkipped) {
                headerSkipped = true;
                continue;
            }
            total++;
            try {
                assets.add(inventory.parse(line));
                parsed++;
            } catch (LineParseException | NumberFormatException e) {
                failed++;
                errors.add(new ParseError(name, i + 1, e instanceof LineParseException ? e.getMessage()
                        : "inventario: VLAN nao numerica", line.length()));
            }
        }
        return new SourceSummary(name, "Inventario de ativos (CSV)", total, parsed, failed);
    }

    private static String firstMeaningfulLine(String[] lines) {
        for (String line : lines) {
            String stripped = line.strip();
            if (!stripped.isEmpty() && !stripped.startsWith("#")) {
                return stripped;
            }
        }
        return null;
    }
}
