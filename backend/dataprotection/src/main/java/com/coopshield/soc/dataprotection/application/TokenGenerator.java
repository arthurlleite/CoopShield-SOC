package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.domain.SensitiveDataType;

/**
 * Porta de saida que deriva o token deterministico de um valor sensivel.
 * Implementacoes devem usar uma funcao com chave secreta (HMAC), de forma
 * que o mesmo valor gere sempre o mesmo token (correlacao) sem que o token
 * permita recuperar ou adivinhar o valor sem a chave.
 */
public interface TokenGenerator {

    /**
     * @param type           tipo do dado (entra na derivacao: o mesmo valor em tipos diferentes gera tokens diferentes)
     * @param canonicalValue valor ja canonicalizado por {@link SensitiveDataType#canonicalize(String)}
     * @return token no formato {@link com.coopshield.soc.dataprotection.domain.TokenFormat}
     */
    String tokenFor(SensitiveDataType type, String canonicalValue);
}
