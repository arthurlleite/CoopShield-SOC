package com.coopshield.soc.logaudit.domain.model;

/**
 * Linha que nao pode ser interpretada. O conteudo bruto nao e guardado
 * (apenas o tamanho), para nao propagar dado inesperado ao relatorio.
 */
public record ParseError(String sourceName, int lineNumber, String reason, int lineLength) {
}
