package com.coopshield.soc.incident.domain;

/**
 * Classificacao final de um incidente encerrado (UC-13). Um verdadeiro
 * positivo precisa percorrer contencao, erradicacao e recuperacao antes do
 * encerramento; falso positivo e positivo benigno (atividade real, porem
 * autorizada) podem ser encerrados direto da investigacao.
 */
public enum IncidentClassification {
    TRUE_POSITIVE,
    FALSE_POSITIVE,
    BENIGN_POSITIVE
}
