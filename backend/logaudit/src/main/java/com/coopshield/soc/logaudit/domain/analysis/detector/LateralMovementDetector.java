package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.analysis.Ipv4;
import com.coopshield.soc.logaudit.domain.analysis.SlidingWindow;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * LA-012 - Movimentacao lateral: um host interno abre conexoes de
 * administracao remota (SMB, RDP, WinRM, SSH, RPC) para muitos hosts internos
 * distintos em pouco tempo.
 */
public final class LateralMovementDetector implements Detector {

    public static final String ID = "LA-012";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        Map<String, List<LogRecord>> bySource = context.bySource(LogSourceType.FIREWALL).stream()
                .filter(r -> Ipv4.isPrivate(r.sourceIp()) && Ipv4.isPrivate(r.destinationIp()))
                .filter(r -> r.destinationPort() != null
                        && context.settings().adminPorts().contains(r.destinationPort()))
                .collect(Collectors.groupingBy(LogRecord::sourceIp, TreeMap::new, Collectors.toList()));
        List<AuditFinding> findings = new ArrayList<>();
        bySource.forEach((ip, records) -> {
            List<LogRecord> window = SlidingWindow.densest(records, context.settings().lateralWindow(),
                    context.settings().lateralDistinctHosts(), LogRecord::destinationIp);
            if (window.isEmpty()) {
                return;
            }
            List<String> targets = window.stream().map(LogRecord::destinationIp).distinct().sorted().toList();
            long allowed = window.stream().filter(r -> AnalysisContext.CONNECTION_ALLOWED.equals(r.action())).count();
            findings.add(FindingBuilder.of(ID)
                    .title("Movimentação lateral a partir de " + context.describeIp(ip))
                    .category("Movimentação lateral")
                    .description("O host " + context.describeIp(ip)
                            + (context.isVpnClient(ip) ? " (cliente VPN)" : "") + " tentou administração remota em "
                            + targets.size() + " hosts internos em até "
                            + context.settings().lateralWindow().toMinutes() + " min: "
                            + targets.stream().map(context::describeIp).collect(Collectors.joining(", ")) + ". "
                            + allowed + " de " + window.size() + " conexões foram permitidas.")
                    .likelihood(4)
                    .impact(context.impactOf(targets, 4))
                    .mitre("T1021.002 Remote Services: SMB/Windows Admin Shares", "Lateral Movement")
                    .killChain("Ações no objetivo (Actions on Objectives)")
                    .iso("A.8.22 Segregação de redes", "A.8.20 Segurança de redes",
                            "A.8.16 Atividades de monitoramento")
                    .nist("DE.CM-01", "PR.IR-01", "RS.MI-01")
                    .recommendation("Isolar o host de origem, bloquear SMB/RDP entre estações (microssegmentação), "
                            + "restringir administração remota a jump servers e investigar a conta em uso.")
                    .falsePositives("Ferramenta de inventário/antivirus corporativo varrendo compartilhamentos a "
                            + "partir de servidor conhecido.")
                    .evidence(window)
                    .build());
        });
        return findings;
    }
}
