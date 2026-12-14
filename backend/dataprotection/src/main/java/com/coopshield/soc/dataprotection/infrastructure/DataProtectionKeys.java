package com.coopshield.soc.dataprotection.infrastructure;

import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Material de chave validado na inicializacao (fail fast). Mensagens de erro
 * nunca incluem o valor da chave - apenas qual propriedade esta invalida.
 *
 * <p>Regras: chave de token em base64 com pelo menos 32 bytes; chave de
 * cifragem em base64 com exatamente 32 bytes (AES-256); identificador de
 * chave nao vazio; chave de token diferente da chave de cifragem
 * (separacao de chaves por finalidade). Valor em branco (ex.: variavel de
 * ambiente declarada sem conteudo no docker-compose) equivale a nao
 * configurado e usa a chave padrao local.
 */
public final class DataProtectionKeys {

    private final byte[] tokenKey;
    private final String encryptionKeyId;
    private final Map<String, byte[]> encryptionKeys;
    private final boolean usingDefaultKeys;

    private DataProtectionKeys(byte[] tokenKey, String encryptionKeyId, Map<String, byte[]> encryptionKeys,
                               boolean usingDefaultKeys) {
        this.tokenKey = tokenKey;
        this.encryptionKeyId = encryptionKeyId;
        this.encryptionKeys = encryptionKeys;
        this.usingDefaultKeys = usingDefaultKeys;
    }

    public static DataProtectionKeys from(DataProtectionProperties properties) {
        String tokenKeyText = orDefault(properties.getToken().getKey(), DataProtectionProperties.DEFAULT_TOKEN_KEY);
        String encryptionKeyText = orDefault(properties.getEncryption().getKey(),
                DataProtectionProperties.DEFAULT_ENCRYPTION_KEY);
        String keyId = orDefault(properties.getEncryption().getKeyId(), DataProtectionProperties.DEFAULT_ENCRYPTION_KEY_ID);

        byte[] tokenKey = decode(tokenKeyText, "coopshield.dataprotection.token.key");
        if (tokenKey.length < 32) {
            throw new IllegalStateException("coopshield.dataprotection.token.key must decode to at least 32 bytes");
        }
        byte[] encryptionKey = decode(encryptionKeyText, "coopshield.dataprotection.encryption.key");
        if (encryptionKey.length != 32) {
            throw new IllegalStateException("coopshield.dataprotection.encryption.key must decode to exactly 32 bytes (AES-256)");
        }
        if (MessageDigest.isEqual(tokenKey, encryptionKey)) {
            throw new IllegalStateException("token key and encryption key must be different");
        }

        Map<String, byte[]> keys = new LinkedHashMap<>();
        keys.put(keyId, encryptionKey);
        properties.getEncryption().getPreviousKeys().forEach((previousId, previousKey) -> {
            if (previousId.equals(keyId)) {
                throw new IllegalStateException("previous encryption key id must differ from the active key id");
            }
            byte[] decoded = decode(previousKey, "coopshield.dataprotection.encryption.previous-keys." + previousId);
            if (decoded.length != 32) {
                throw new IllegalStateException("coopshield.dataprotection.encryption.previous-keys." + previousId
                        + " must decode to exactly 32 bytes (AES-256)");
            }
            keys.put(previousId, decoded);
        });

        boolean usingDefaults = tokenKeyText.equals(DataProtectionProperties.DEFAULT_TOKEN_KEY)
                || encryptionKeyText.equals(DataProtectionProperties.DEFAULT_ENCRYPTION_KEY);
        return new DataProtectionKeys(tokenKey, keyId, Map.copyOf(keys), usingDefaults);
    }

    public byte[] tokenKey() {
        return tokenKey.clone();
    }

    public String encryptionKeyId() {
        return encryptionKeyId;
    }

    public Map<String, byte[]> encryptionKeys() {
        return encryptionKeys;
    }

    public boolean usingDefaultKeys() {
        return usingDefaultKeys;
    }

    @Override
    public String toString() {
        return "DataProtectionKeys[encryptionKeyId=" + encryptionKeyId + "]";
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static byte[] decode(String base64, String property) {
        try {
            return Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(property + " must be valid base64");
        }
    }
}
