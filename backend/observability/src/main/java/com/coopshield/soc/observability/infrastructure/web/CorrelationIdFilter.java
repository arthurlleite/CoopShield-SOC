package com.coopshield.soc.observability.infrastructure.web;

import com.coopshield.soc.sharedkernel.identifiers.CorrelationId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Garante um correlation ID em toda requisicao HTTP (RNF-04): reaproveita o
 * cabecalho {@value #HEADER} quando ele e um UUID valido, senao gera um novo.
 * O valor vai para o MDC (aparece em todo log da requisicao, inclusive no
 * formato estruturado ECS) e volta no cabecalho da resposta, para o cliente
 * citar o ID ao reportar um problema. Um cabecalho fora do formato e
 * descartado em vez de copiado, o que impede injecao de conteudo nos logs.
 */
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String correlationId = resolve(request.getHeader(HEADER));
        MDC.put(MDC_KEY, correlationId);
        response.setHeader(HEADER, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    static String resolve(String header) {
        if (header != null && !header.isBlank() && header.length() <= 36) {
            try {
                return CorrelationId.of(header.trim()).toString();
            } catch (IllegalArgumentException invalid) {
                // Cai para um ID novo: nunca copiamos um valor livre para o log.
            }
        }
        return CorrelationId.newId().toString();
    }
}
