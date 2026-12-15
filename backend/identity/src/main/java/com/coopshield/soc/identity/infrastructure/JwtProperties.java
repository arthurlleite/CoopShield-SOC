package com.coopshield.soc.identity.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuracao do emissor/validador de access tokens (JWT). O valor padrao
 * de {@code secret} serve apenas para execucao local/demonstracao com
 * dados sinteticos; qualquer uso além disso deve sobrescrever
 * {@code coopshield.security.jwt.secret} via variavel de ambiente,
 * nunca no repositorio (ver docs/adr/ADR-004-tokenizacao.md).
 */
@ConfigurationProperties(prefix = "coopshield.security.jwt")
public class JwtProperties {

    /** Segredo publico, versionado no repositorio: so serve para a demonstracao local. */
    public static final String LOCAL_DEFAULT_SECRET = "local-only-synthetic-development-secret-key-not-for-production-use";

    private String secret = LOCAL_DEFAULT_SECRET;
    private Duration accessTokenTtl = Duration.ofMinutes(15);

    public String getSecret() {
        return secret;
    }

    /** Valor em branco (variavel de ambiente vazia no compose) mantem o segredo local padrao. */
    public void setSecret(String secret) {
        this.secret = secret == null || secret.isBlank() ? LOCAL_DEFAULT_SECRET : secret;
    }

    public boolean isUsingLocalDefaultSecret() {
        return LOCAL_DEFAULT_SECRET.equals(secret);
    }

    public Duration getAccessTokenTtl() {
        return accessTokenTtl;
    }

    public void setAccessTokenTtl(Duration accessTokenTtl) {
        this.accessTokenTtl = accessTokenTtl;
    }
}
