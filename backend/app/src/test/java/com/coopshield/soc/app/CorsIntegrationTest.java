package com.coopshield.soc.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CORS para o frontend (Live Mode, Fase 10): preflight de uma origem
 * permitida responde com a origem exata; uma origem desconhecida e recusada.
 */
class CorsIntegrationTest extends AbstractIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void preflightFromTheGithubPagesSiteIsAllowed() {
        ResponseEntity<String> response = preflight("https://arthurlleite.github.io");

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isEqualTo("https://arthurlleite.github.io");
        assertThat(response.getHeaders().getAccessControlAllowCredentials()).isFalse();
        // Nomes de cabecalho HTTP nao diferenciam maiusculas; o Spring ecoa o que o navegador pediu.
        assertThat(response.getHeaders().getAccessControlAllowHeaders()).anyMatch("authorization"::equalsIgnoreCase);
    }

    @Test
    void preflightFromAnUnknownOriginIsRejected() {
        ResponseEntity<String> response = preflight("https://evil.example");

        assertThat(response.getStatusCode().value()).isEqualTo(403);
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isNull();
    }

    private ResponseEntity<String> preflight(String origin) {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin(origin);
        headers.setAccessControlRequestMethod(HttpMethod.GET);
        headers.set(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization");
        return restTemplate.exchange("http://localhost:" + port + "/api/v1/risk/assessments", HttpMethod.OPTIONS,
                new HttpEntity<>(headers), String.class);
    }
}
