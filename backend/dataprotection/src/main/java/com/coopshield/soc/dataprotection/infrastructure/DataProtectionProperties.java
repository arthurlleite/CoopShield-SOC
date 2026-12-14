package com.coopshield.soc.dataprotection.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configuracao do modulo dataprotection ({@code coopshield.dataprotection.*}).
 *
 * <p>Mesmo criterio de {@code JwtProperties} (modulo identity): as chaves
 * padrao servem apenas para execucao local/demonstracao com dados
 * sinteticos e sao publicas (estao no repositorio). Qualquer uso alem disso
 * deve sobrescreve-las por variavel de ambiente -
 * {@code COOPSHIELD_DATAPROTECTION_TOKEN_KEY},
 * {@code COOPSHIELD_DATAPROTECTION_ENCRYPTION_KEY} e
 * {@code COOPSHIELD_DATAPROTECTION_ENCRYPTION_KEYID} - com 32 bytes
 * aleatorios em base64 cada (ex.: {@code openssl rand -base64 32}). A
 * aplicacao registra um aviso na inicializacao enquanto as chaves padrao
 * estiverem em uso e falha na inicializacao se uma chave informada for
 * invalida, curta, ou se as duas chaves forem iguais (ver
 * {@link DataProtectionKeys}).
 */
@ConfigurationProperties(prefix = "coopshield.dataprotection")
public class DataProtectionProperties {

    public static final String DEFAULT_TOKEN_KEY = "bG9jYWwtb25seS1zeW50aGV0aWMtdG9rZW4ta2V5ISE=";
    public static final String DEFAULT_ENCRYPTION_KEY = "bG9jYWwtb25seS1zeW50aGV0aWMtYWVzMjU2LWtleSE=";
    public static final String DEFAULT_ENCRYPTION_KEY_ID = "local-dev-v1";

    private final Token token = new Token();
    private final Encryption encryption = new Encryption();
    private final Detokenization detokenization = new Detokenization();

    public Token getToken() {
        return token;
    }

    public Encryption getEncryption() {
        return encryption;
    }

    public Detokenization getDetokenization() {
        return detokenization;
    }

    /** Chave HMAC usada para derivar tokens deterministicos (base64, minimo 32 bytes). */
    public static class Token {

        private String key = DEFAULT_TOKEN_KEY;

        public String getKey() {
            return key;
        }

        public void setKey(String key) {
            this.key = key;
        }
    }

    /**
     * Chave AES-256 do cofre (base64, exatamente 32 bytes), seu identificador
     * e, opcionalmente, chaves anteriores ainda necessarias para decifrar
     * valores gravados antes de uma rotacao ({@code previous-keys.<keyId>}).
     */
    public static class Encryption {

        private String key = DEFAULT_ENCRYPTION_KEY;
        private String keyId = DEFAULT_ENCRYPTION_KEY_ID;
        private Map<String, String> previousKeys = new LinkedHashMap<>();

        public String getKey() {
            return key;
        }

        public void setKey(String key) {
            this.key = key;
        }

        public String getKeyId() {
            return keyId;
        }

        public void setKeyId(String keyId) {
            this.keyId = keyId;
        }

        public Map<String, String> getPreviousKeys() {
            return previousKeys;
        }

        public void setPreviousKeys(Map<String, String> previousKeys) {
            this.previousKeys = previousKeys;
        }
    }

    /** Parametros da politica de destokenizacao (RF-07). */
    public static class Detokenization {

        private int minJustificationLength = 20;
        private int maxJustificationLength = 500;
        private int maxRequestsPerHour = 30;

        public int getMinJustificationLength() {
            return minJustificationLength;
        }

        public void setMinJustificationLength(int minJustificationLength) {
            this.minJustificationLength = minJustificationLength;
        }

        public int getMaxJustificationLength() {
            return maxJustificationLength;
        }

        public void setMaxJustificationLength(int maxJustificationLength) {
            this.maxJustificationLength = maxJustificationLength;
        }

        public int getMaxRequestsPerHour() {
            return maxRequestsPerHour;
        }

        public void setMaxRequestsPerHour(int maxRequestsPerHour) {
            this.maxRequestsPerHour = maxRequestsPerHour;
        }
    }
}
