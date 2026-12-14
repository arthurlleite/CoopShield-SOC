package com.coopshield.soc.dataprotection.application;

import java.util.Map;

/**
 * Porta de entrada do modulo dataprotection usada pelo pipeline de eventos
 * ({@code eventnormalization}) antes de qualquer persistencia ou publicacao
 * (RF-04/RF-05, docs/adr/ADR-004-tokenizacao.md). E a unica forma de outro
 * modulo pedir tokenizacao: a logica de classificacao, as chaves e o cofre
 * permanecem internos a dataprotection.
 */
public interface EventDataProtection {

    /**
     * Classifica e tokeniza um conjunto de campos identificados por caminho
     * (ex.: {@code actor.userId}, {@code metadata.customerCpf}). Campos nao
     * sensiveis voltam inalterados.
     */
    ProtectedFields protect(Map<String, String> fieldsByPath);
}
