package com.coopshield.soc.dataprotection.application;

/**
 * Porta de saida de cifragem autenticada do valor guardado atras de um
 * token. O {@code associatedData} (o proprio token) entra na autenticacao:
 * um valor cifrado copiado para outro registro do cofre deixa de decifrar.
 */
public interface ValueCipher {

    EncryptedValue encrypt(String plaintext, String associatedData);

    /**
     * @throws VaultIntegrityException se a verificacao de integridade falhar
     *                                 (dado adulterado, AAD diferente ou chave desconhecida)
     */
    String decrypt(EncryptedValue value, String associatedData);
}
