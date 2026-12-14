package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * LA-010 - Dispositivos (MAC) observados nos logs que nao constam do
 * inventario de ativos. So roda quando ha inventario: sem linha de base nao
 * ha como afirmar que um dispositivo e desconhecido. Em trafego roteado
 * (origem externa ou cliente VPN) o MAC do firewall e o do ultimo salto, por
 * isso e ignorado.
 */
public final class UnknownDeviceDetector implements Detector {

    public static final String ID = "LA-010";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        if (!context.hasInventory()) {
            return List.of();
        }
        Map<String, List<LogRecord>> unknown = context.records().stream()
                .filter(r -> r.sourceMac() != null && context.assetByMac(r.sourceMac()).isEmpty())
                .filter(r -> !context.macIsFromRoutedHop(r))
                .collect(Collectors.groupingBy(LogRecord::sourceMac, TreeMap::new, Collectors.toList()));
        if (unknown.isEmpty()) {
            return List.of();
        }
        String detail = unknown.entrySet().stream().map(e -> {
            List<LogRecord> rs = e.getValue();
            String host = rs.stream().map(LogRecord::hostName).filter(Objects::nonNull).findFirst()
                    .orElse("hostname desconhecido");
            String ips = rs.stream().map(LogRecord::sourceIp).filter(Objects::nonNull).distinct()
                    .collect(Collectors.joining("/"));
            String vlans = rs.stream().map(LogRecord::vlanId).filter(Objects::nonNull).distinct()
                    .map(String::valueOf).collect(Collectors.joining("/"));
            return e.getKey() + " (" + host + ", IP " + ips + (vlans.isEmpty() ? "" : ", VLAN " + vlans) + ")";
        }).collect(Collectors.joining("; "));
        boolean authenticated = unknown.values().stream().flatMap(List::stream)
                .anyMatch(r -> AnalysisContext.LOGIN.equals(r.action()) && r.isSuccess());
        return List.of(FindingBuilder.of(ID)
                .title("Dispositivos nao inventariados na rede (" + unknown.size() + ")")
                .category("Gestao de ativos")
                .description(unknown.size() + " endereco(s) MAC sem registro no inventario: " + detail + "."
                        + (authenticated ? " Ao menos um deles AUTENTICOU com sucesso em conta corporativa." : ""))
                .likelihood(authenticated ? 4 : 3)
                .impact(4)
                .mitre("T1200 Hardware Additions", "Initial Access")
                .killChain("Entrega (Delivery)")
                .iso("A.5.9 Inventario de informacoes e outros ativos associados",
                        "A.8.1 Dispositivos endpoint do usuario", "A.8.20 Seguranca de redes")
                .nist("ID.AM-01", "DE.CM-01")
                .recommendation("Implantar NAC/802.1X para bloquear dispositivos nao registrados, conciliar o "
                        + "inventario (CMDB) com o DHCP semanalmente e verificar fisicamente os dispositivos.")
                .falsePositives("Equipamento novo ainda nao cadastrado; MAC aleatorio (privacidade) de celulares "
                        + "na rede de convidados.")
                .evidence(unknown.values().stream().flatMap(List::stream).toList())
                .build());
    }
}
