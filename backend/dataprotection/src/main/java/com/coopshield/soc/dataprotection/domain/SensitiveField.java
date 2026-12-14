package com.coopshield.soc.dataprotection.domain;

import java.util.Objects;

/**
 * Campo identificado como sensivel, com a explicacao de por que foi
 * identificado. Nunca carrega o valor em texto puro.
 *
 * @param path       caminho do campo no evento (ex.: {@code metadata.customerCpf})
 * @param type       tipo de dado sensivel reconhecido
 * @param detectedBy se foi reconhecido pelo nome do campo ou pelo formato do valor
 * @param rule       identificador legivel da regra aplicada (ex.: {@code field-name:cpf})
 */
public record SensitiveField(String path, SensitiveDataType type, DetectionMethod detectedBy, String rule) {

    public SensitiveField {
        Objects.requireNonNull(path, "path must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(detectedBy, "detectedBy must not be null");
        Objects.requireNonNull(rule, "rule must not be null");
    }
}
