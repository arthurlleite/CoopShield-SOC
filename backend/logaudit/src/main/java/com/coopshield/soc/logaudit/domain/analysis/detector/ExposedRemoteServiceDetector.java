package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.analysis.Ipv4;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * LA-004 - Servico de administracao remota (RDP, SSH, SMB, WinRM, Telnet)
 * aceito pelo firewall a partir da internet.
 */
public final class ExposedRemoteServiceDetector implements Detector {

    public static final String ID = "LA-004";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        Set<Integer> adminPorts = context.settings().adminPorts();
        Map<String, List<LogRecord>> byService = context.bySource(LogSourceType.FIREWALL).stream()
                .filter(r -> AnalysisContext.CONNECTION_ALLOWED.equals(r.action()))
                .filter(r -> Ipv4.isExternal(r.sourceIp()) && Ipv4.isPrivate(r.destinationIp()))
                .filter(r -> r.destinationPort() != null && adminPorts.contains(r.destinationPort()))
                .collect(Collectors.groupingBy(r -> r.destinationIp() + ":" + r.destinationPort(), TreeMap::new,
                        Collectors.toList()));
        List<AuditFinding> findings = new ArrayList<>();
        byService.forEach((service, records) -> {
            LogRecord first = records.getFirst();
            String dst = first.destinationIp();
            int port = first.destinationPort();
            long sources = records.stream().map(LogRecord::sourceIp).distinct().count();
            String transport = first.transport() == null ? "" : first.transport().toUpperCase(Locale.ROOT) + " ";
            findings.add(FindingBuilder.of(ID)
                    .title("Servico " + serviceName(port) + " exposto a internet em " + context.describeIp(dst))
                    .category("Seguranca de rede e perimetro")
                    .description(records.size() + " conexoes " + transport + "aceitas de " + sources
                            + " origem(ns) externa(s) para " + context.describeIp(dst) + " porta " + port + " ("
                            + serviceName(port) + "). Servicos de administracao remota expostos sao um dos "
                            + "principais vetores de ransomware.")
                    .likelihood(4)
                    .impact(context.impactOf(List.of(dst), 4))
                    .mitre("T1133 External Remote Services", "Initial Access")
                    .killChain("Entrega (Delivery)")
                    .iso("A.8.20 Seguranca de redes", "A.8.21 Seguranca dos servicos de rede",
                            "A.8.22 Segregacao de redes")
                    .nist("PR.IR-01", "PR.PS-01", "ID.RA-01")
                    .recommendation("Remover a regra de publicacao direta; acesso administrativo somente via VPN "
                            + "com MFA/ZTNA e bastion com PAM (gravacao de sessao). Recertificar regras de firewall "
                            + "periodicamente.")
                    .falsePositives("Nenhum aceitavel para administracao remota direta pela internet.")
                    .asset(dst + ":" + port)
                    .evidence(records)
                    .build());
        });
        return findings;
    }

    static String serviceName(int port) {
        return switch (port) {
            case 22 -> "SSH";
            case 23 -> "Telnet";
            case 135 -> "MS-RPC";
            case 445 -> "SMB";
            case 3389 -> "RDP";
            case 5985, 5986 -> "WinRM";
            default -> "porta " + port;
        };
    }
}
