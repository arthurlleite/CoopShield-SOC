package com.coopshield.soc.dataprotection.application;

import java.util.Optional;

/**
 * Porta de saida do cofre de tokens (colecao {@code token_vault}). Apenas o
 * modulo dataprotection a conhece - nenhum outro modulo le o cofre
 * (docs/architecture/overview.md, secao "Limites de Dominio").
 */
public interface TokenVault {

    boolean contains(String token);

    /** Grava o registro se o token ainda nao existir; um token ja existente nunca e sobrescrito. */
    void storeIfAbsent(VaultEntry entry);

    Optional<VaultEntry> find(String token);
}
