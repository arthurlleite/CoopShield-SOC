package com.coopshield.soc.dataprotection.infrastructure.web;

import com.coopshield.soc.dataprotection.application.ClassificationPreview;

import java.util.List;

/** Pre-visualizacao da classificacao: apenas tipo, regra e valor mascarado de cada campo sensivel. */
public record ClassifyResponse(String dataClassification, List<Field> sensitiveFields) {

    static ClassifyResponse from(ClassificationPreview preview) {
        return new ClassifyResponse(preview.classification().name(), preview.sensitiveFields().stream()
                .map(field -> new Field(field.path(), field.type().name(), field.detectedBy().name(), field.rule(),
                        field.classification().name(), field.maskedValue()))
                .toList());
    }

    public record Field(String path, String type, String detectedBy, String rule, String classification,
                        String maskedValue) {
    }
}
