package com.coopshield.soc.logaudit.domain.analysis;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

/**
 * Limites de deteccao e premissas do ambiente auditado. Todos os valores sao
 * explicitos e documentados em docs/adr/ADR-016-auditoria-automatizada-de-logs.md:
 * nenhum detector usa numero "magico" que nao esteja aqui.
 *
 * @param timezone                 fuso usado para horario comercial e para o relatorio
 * @param businessStartHour        inicio do expediente (inclusive)
 * @param businessEndHour          fim do expediente (exclusive)
 * @param bruteForceFailures       falhas do mesmo usuario na janela para caracterizar forca bruta
 * @param bruteForceWindow         janela da forca bruta
 * @param sprayDistinctUsers       usuarios distintos com falha a partir do mesmo IP (password spraying)
 * @param sprayWindow              janela do password spraying
 * @param scanDistinctPorts        portas distintas tocadas pela mesma origem para caracterizar varredura
 * @param scanWindow               janela da varredura
 * @param lateralDistinctHosts     hosts internos distintos acessados em portas de administracao
 * @param lateralWindow            janela da movimentacao lateral
 * @param exfiltrationBytes        bytes enviados de um host interno a um destino externo
 * @param impossibleTravelKmh      velocidade acima da qual dois logins sao fisicamente impossiveis
 * @param impossibleTravelMinKm    distancia minima para considerar viagem (evita ruido de GeoIP)
 * @param adminPorts               portas de administracao remota (SSH, Telnet, SMB, RDP, WinRM, RPC)
 * @param serviceAccountPrefixes   prefixos de contas de servico/privilegiadas
 * @param untrustedVlans           VLANs que nunca deveriam alcancar redes internas (ex.: convidados)
 * @param vpnPoolCidrs             faixas entregues a clientes VPN (MAC observado nao e do host)
 */
public record AnalysisSettings(
        ZoneId timezone,
        int businessStartHour,
        int businessEndHour,
        int bruteForceFailures,
        Duration bruteForceWindow,
        int sprayDistinctUsers,
        Duration sprayWindow,
        int scanDistinctPorts,
        Duration scanWindow,
        int lateralDistinctHosts,
        Duration lateralWindow,
        long exfiltrationBytes,
        double impossibleTravelKmh,
        double impossibleTravelMinKm,
        Set<Integer> adminPorts,
        List<String> serviceAccountPrefixes,
        Set<Integer> untrustedVlans,
        List<String> vpnPoolCidrs
) {

    public static AnalysisSettings defaults() {
        return new AnalysisSettings(
                ZoneId.of("America/Sao_Paulo"), 7, 20,
                5, Duration.ofMinutes(10),
                5, Duration.ofMinutes(30),
                10, Duration.ofMinutes(5),
                5, Duration.ofMinutes(30),
                500L * 1024 * 1024,
                900.0, 500.0,
                Set.of(22, 23, 135, 445, 3389, 5985, 5986),
                List.of("svc-", "admin", "root"),
                Set.of(99),
                List.of("10.10.200.0/24"));
    }
}
