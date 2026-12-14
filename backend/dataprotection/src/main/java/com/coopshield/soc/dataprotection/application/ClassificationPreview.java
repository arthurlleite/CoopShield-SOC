package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.domain.DetectionMethod;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import com.coopshield.soc.sharedkernel.event.DataClassification;

import java.util.List;

/**
 * Pre-visualizacao da classificacao de um conjunto de campos, apenas com
 * valores mascarados (nunca o valor em claro, nunca o token).
 */
public record ClassificationPreview(DataClassification classification, List<Field> sensitiveFields) {

    public ClassificationPreview {
        sensitiveFields = List.copyOf(sensitiveFields);
    }

    public record Field(String path, SensitiveDataType type, DetectionMethod detectedBy, String rule,
                        DataClassification classification, String maskedValue) {
    }
}
