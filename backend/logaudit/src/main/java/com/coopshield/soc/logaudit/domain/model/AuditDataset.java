package com.coopshield.soc.logaudit.domain.model;

import java.util.Comparator;
import java.util.List;

/**
 * Resultado da leitura de todas as fontes de uma auditoria: registros
 * normalizados em ordem cronologica, inventario de ativos e erros de leitura.
 */
public record AuditDataset(List<LogRecord> records, List<Asset> assets, List<SourceSummary> sources,
                           List<ParseError> parseErrors) {

    public AuditDataset {
        records = records.stream().sorted(Comparator.comparing(LogRecord::timestamp)
                .thenComparing(LogRecord::sourceName).thenComparingInt(LogRecord::lineNumber)).toList();
        assets = List.copyOf(assets);
        sources = List.copyOf(sources);
        parseErrors = List.copyOf(parseErrors);
    }
}
