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
 * LA-003 - Varredura de portas: a mesma origem toca muitas portas distintas
 * em pouco tempo. Externa = reconhecimento (T1595); interna = descoberta apos
 * intrusao (T1046), bem mais grave.
 */
public final class PortScanDetector implements Detector {

    public static final String ID = "LA-003";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        Map<String, List<LogRecord>> bySource = context.bySource(LogSourceType.FIREWALL).stream()
                .filter(r -> r.sourceIp() != null && r.destinationPort() != null)
                .collect(Collectors.groupingBy(LogRecord::sourceIp, TreeMap::new, Collectors.toList()));
        List<AuditFinding> findings = new ArrayList<>();
        bySource.forEach((ip, records) -> {
            List<LogRecord> window = SlidingWindow.densest(records, context.settings().scanWindow(),
                    context.settings().scanDistinctPorts(), LogRecord::destinationPort);
            if (window.isEmpty()) {
                return;
            }
            boolean external = Ipv4.isExternal(ip);
            long distinctPorts = window.stream().map(LogRecord::destinationPort).distinct().count();
            String ports = window.stream().map(LogRecord::destinationPort).distinct().sorted()
                    .map(String::valueOf).collect(Collectors.joining(", "));
            long denied = window.stream().filter(r -> AnalysisContext.CONNECTION_DENIED.equals(r.action())).count();
            long allowed = window.size() - denied;
            String targets = window.stream().map(LogRecord::destinationIp).distinct().sorted()
                    .map(context::describeIp).collect(Collectors.joining(", "));
            findings.add(FindingBuilder.of(ID)
                    .title((external ? "Varredura de portas externa" : "Varredura de portas INTERNA")
                            + " a partir de " + ip)
                    .category("Reconhecimento e descoberta")
                    .description("A origem " + ip + " testou " + distinctPorts + " portas distintas (" + ports
                            + ") em " + targets + " dentro de " + context.settings().scanWindow().toMinutes()
                            + " min: " + denied + " bloqueadas e " + allowed + " permitidas pelo firewall."
                            + (allowed > 0 ? " As portas permitidas indicam superficie de ataque exposta." : ""))
                    .likelihood(4)
                    .impact(external ? (allowed > 0 ? 3 : 2) : 4)
                    .mitre(external ? "T1595.001 Active Scanning: Scanning IP Blocks"
                            : "T1046 Network Service Discovery", external ? "Reconnaissance" : "Discovery")
                    .killChain("Reconhecimento (Reconnaissance)")
                    .iso("A.8.20 Segurança de redes", "A.8.16 Atividades de monitoramento",
                            "A.8.8 Gestão de vulnerabilidades técnicas")
                    .nist("DE.CM-01", "ID.RA-01")
                    .recommendation(external
                            ? "Bloquear a origem (lista de bloqueio/IPS), revisar as regras que permitiram portas "
                                    + "e reduzir a superficie exposta ao mínimo necessário."
                            : "Isolar o host de origem (EDR/NAC), verificar comprometimento e investigar a conta "
                                    + "logada nele no horário da varredura.")
                    .falsePositives("Scanner de vulnerabilidades autorizado (janela de pentest) - manter lista de "
                            + "origens autorizadas.")
                    .evidence(window)
                    .build());
        });
        return findings;
    }
}
