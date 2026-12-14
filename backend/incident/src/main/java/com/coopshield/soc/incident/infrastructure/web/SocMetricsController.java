package com.coopshield.soc.incident.infrastructure.web;

import com.coopshield.soc.incident.application.SocMetricsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Metricas do dashboard do SOC (RF-16). Leitura tambem liberada ao AUDITOR
 * ("Visualizar dashboard SOC - somente leitura" em
 * docs/architecture/roles-permissions.md); a regra de rota correspondente
 * fica em {@code SecurityConfig}.
 */
@RestController
public class SocMetricsController {

    private final SocMetricsService metricsService;

    public SocMetricsController(SocMetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @GetMapping("/api/v1/soc/metrics")
    @PreAuthorize("hasAnyRole('SOC_ANALYST', 'SOC_MANAGER', 'AUDITOR')")
    public SocMetricsResponse metrics() {
        return SocMetricsResponse.from(metricsService.current());
    }
}
