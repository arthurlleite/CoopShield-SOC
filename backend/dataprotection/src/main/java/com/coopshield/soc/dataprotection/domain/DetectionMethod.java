package com.coopshield.soc.dataprotection.domain;

/**
 * Como um campo sensivel foi reconhecido. A regra por nome de campo tem
 * precedencia: o nome declara a intencao de quem produziu o evento, mesmo
 * quando o valor esta malformado.
 */
public enum DetectionMethod {
    FIELD_NAME,
    VALUE_PATTERN
}
