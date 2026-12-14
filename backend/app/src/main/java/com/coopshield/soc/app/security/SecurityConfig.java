package com.coopshield.soc.app.security;

import com.coopshield.soc.accesscontrol.infrastructure.JwtAuthenticationFilter;
import com.coopshield.soc.accesscontrol.infrastructure.RestAccessDeniedHandler;
import com.coopshield.soc.accesscontrol.infrastructure.RestAuthenticationEntryPoint;
import com.coopshield.soc.sharedkernel.identity.Role;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Cadeia de filtros de seguranca do CoopShield SOC: API stateless
 * autenticada por JWT (sem sessao, sem CSRF, sem login por formulario),
 * com regras de autorizacao por prefixo de rota mapeadas aos perfis
 * definidos em docs/architecture/roles-permissions.md.
 *
 * <p>As regras por prefixo valem tambem para rotas ainda sem controlador,
 * o que os testes de integracao validam pela distincao entre 403
 * (bloqueado pela regra de autorizacao) e 404 (rota liberada, mas sem
 * endpoint). Desde a Fase 8, {@code /api/v1/soc} atende alertas,
 * incidentes e playbooks (SOC_ANALYST/SOC_MANAGER); a leitura das metricas
 * do dashboard ({@code GET /api/v1/soc/metrics}) tambem e liberada ao
 * AUDITOR, conforme "Visualizar dashboard SOC (somente leitura)" em
 * docs/architecture/roles-permissions.md.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler
    ) throws Exception {
        http
                // CORS antes da autenticacao: o preflight (OPTIONS) nao leva token - ver CorsConfig.
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/actuator/health", "/actuator/health/**", "/actuator/info",
                                "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
                                "/api/v1/auth/**", "/error"
                        ).permitAll()
                        // Coleta do Prometheus: o endpoint so e exposto no perfil docker, numa porta de
                        // gerenciamento interna da rede do compose (ADR-019), nunca na porta publica.
                        .requestMatchers("/actuator/prometheus").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole(Role.IT_ADMIN.name())
                        // Auditoria de logs: lida pelo auditor e pela gestao do SOC (comite de riscos).
                        .requestMatchers("/api/v1/audit/log-audits", "/api/v1/audit/log-audits/**")
                        .hasAnyRole(Role.AUDITOR.name(), Role.SOC_MANAGER.name())
                        .requestMatchers("/api/v1/audit/**").hasRole(Role.AUDITOR.name())
                        // Protecao de dados (Fase 9): historico de destokenizacao e trilha de auditoria,
                        // lida pelo auditor e pela gestao do SOC; destokenizacao e pre-visualizacao de
                        // classificacao para quem a matriz de perfis permite solicitar destokenizacao.
                        .requestMatchers(HttpMethod.GET, "/api/v1/data-protection/detokenizations")
                        .hasAnyRole(Role.AUDITOR.name(), Role.SOC_MANAGER.name())
                        .requestMatchers("/api/v1/data-protection/**")
                        .hasAnyRole(Role.SOC_ANALYST.name(), Role.SOC_MANAGER.name(), Role.AUDITOR.name())
                        // Dashboard do SOC (Fase 8): o auditor le as metricas, somente leitura.
                        .requestMatchers(HttpMethod.GET, "/api/v1/soc/metrics")
                        .hasAnyRole(Role.SOC_ANALYST.name(), Role.SOC_MANAGER.name(), Role.AUDITOR.name())
                        .requestMatchers("/api/v1/soc/**").hasAnyRole(Role.SOC_ANALYST.name(), Role.SOC_MANAGER.name())
                        .anyRequest().authenticated())
                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
