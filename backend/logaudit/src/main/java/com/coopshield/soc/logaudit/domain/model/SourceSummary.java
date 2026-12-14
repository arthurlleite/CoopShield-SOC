package com.coopshield.soc.logaudit.domain.model;

/**
 * Estatistica de leitura de uma fonte de log - base do KRI de qualidade de
 * coleta (ISO/IEC 27001:2022 A.8.15).
 */
public record SourceSummary(String name, String detectedFormat, int totalLines, int parsedRecords, int parseErrors) {
}
