package com.coopshield.soc.app.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Origens de navegador autorizadas a chamar a API (CORS). O padrao cobre o
 * servidor de desenvolvimento do Vite, o preview, o frontend do
 * docker-compose e o site publico no GitHub Pages (que pode se conectar a um
 * backend rodando na maquina do usuario - Live Mode, Fase 10).
 *
 * @param allowedOrigins origens exatas (esquema + host + porta), sem curingas
 */
@ConfigurationProperties(prefix = "coopshield.web.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        if (allowedOrigins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalArgumentException("coopshield.web.cors.allowed-origins must list exact origins, not wildcards");
        }
    }
}
