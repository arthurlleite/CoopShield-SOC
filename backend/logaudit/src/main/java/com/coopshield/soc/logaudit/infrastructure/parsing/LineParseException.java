package com.coopshield.soc.logaudit.infrastructure.parsing;

/**
 * Linha que nao segue o formato esperado. A mensagem e curta e nunca inclui
 * o conteudo da linha (que pode conter dado inesperado).
 */
class LineParseException extends RuntimeException {

    LineParseException(String reason) {
        super(reason);
    }
}
