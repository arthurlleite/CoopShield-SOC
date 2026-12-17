package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.analysis.Ipv4;
import com.coopshield.soc.logaudit.domain.model.Asset;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * LA-009 - Conflito IP x MAC (camada 2): o mesmo IP interno aparece com mais
 * de um endereco MAC, ou com MAC diferente do inventario. Indicador de ARP
 * spoofing (man-in-the-middle) ou de dispositivo clonando identidade.
 * Clientes VPN sao ignorados (o MAC observado e o do concentrador).
 */
public final class IpMacConflictDetector implements Detector {

    public static final String ID = "LA-009";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        Map<String, List<LogRecord>> byIp = context.records().stream()
                .filter(r -> r.sourceType() == LogSourceType.FIREWALL || r.sourceType() == LogSourceType.DHCP)
                .filter(r -> r.sourceMac() != null && Ipv4.isPrivate(r.sourceIp())
                        && !context.isVpnClient(r.sourceIp()))
                .collect(Collectors.groupingBy(LogRecord::sourceIp, TreeMap::new, Collectors.toList()));
        List<AuditFinding> findings = new ArrayList<>();
        byIp.forEach((ip, records) -> {
            TreeSet<String> macs = records.stream().map(LogRecord::sourceMac)
                    .collect(Collectors.toCollection(TreeSet::new));
            Optional<Asset> registered = context.assetByIp(ip);
            registered.map(Asset::mac).map(String::toLowerCase).ifPresent(macs::add);
            if (macs.size() < 2) {
                return;
            }
            String expected = registered.map(a -> " O inventário registra " + a.mac() + " (" + a.hostname() + ").")
                    .orElse("");
            List<LogRecord> divergent = registered
                    .map(a -> records.stream().filter(r -> !r.sourceMac().equalsIgnoreCase(a.mac())).toList())
                    .orElse(records);
            findings.add(FindingBuilder.of(ID)
                    .title("Conflito IP x MAC em " + context.describeIp(ip) + " (possível ARP spoofing)")
                    .category("Segurança de rede e perímetro")
                    .description("O IP " + ip + " foi observado com " + macs.size() + " endereços MAC distintos: "
                            + String.join(", ", macs) + "." + expected
                            + " Um host respondendo pelo IP de outro permite interceptar tráfego (MITM).")
                    .likelihood(4)
                    .impact(context.impactOf(List.of(ip), 4))
                    .mitre("T1557.002 Adversary-in-the-Middle: ARP Cache Poisoning",
                            "Credential Access / Collection")
                    .killChain("Exploração (Exploitation)")
                    .iso("A.8.20 Segurança de redes", "A.8.22 Segregação de redes", "A.5.9 Inventário de ativos")
                    .nist("DE.CM-01", "PR.IR-01")
                    .recommendation("Habilitar DHCP snooping + Dynamic ARP Inspection e port security nos switches, "
                            + "localizar a porta física do MAC divergente e isola-la.")
                    .falsePositives("Troca de placa de rede sem atualização do inventário; cluster com IP virtual "
                            + "(VRRP/HSRP).")
                    .evidence(divergent.isEmpty() ? records : divergent)
                    .build());
        });
        return findings;
    }
}
