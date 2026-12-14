package com.coopshield.soc.dataprotection.application;

/**
 * Falha de verificacao de integridade ao decifrar um valor do cofre. A
 * mensagem e propositalmente generica: nunca inclui token, valor cifrado ou
 * detalhes da chave.
 */
public class VaultIntegrityException extends RuntimeException {

    public VaultIntegrityException(String message) {
        super(message);
    }
}
