package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.domain.SensitiveField;
import com.coopshield.soc.sharedkernel.event.DataClassification;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Resultado da protecao de um conjunto de campos: os mesmos caminhos, com os
 * valores sensiveis substituidos por tokens, a classificacao do conjunto e a
 * lista explicavel dos campos tokenizados.
 */
public record ProtectedFields(Map<String, String> values, DataClassification classification,
                              List<SensitiveField> sensitiveFields) {

    public ProtectedFields {
        Objects.requireNonNull(classification, "classification must not be null");
        values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
        sensitiveFields = List.copyOf(sensitiveFields);
    }

    /** Valor protegido de um caminho, ou {@code null} se o caminho nao foi informado. */
    public String get(String path) {
        return values.get(path);
    }
}
