package com.coopshield.soc.logaudit.application;

import java.util.Objects;

/**
 * Uma fonte de log a auditar: nome (arquivo) e conteudo textual completo.
 */
public record LogSource(String name, String content) {

    public LogSource {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(content, "content must not be null");
    }
}
