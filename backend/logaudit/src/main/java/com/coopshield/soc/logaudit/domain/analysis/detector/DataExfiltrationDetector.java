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
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * LA-013 - Possivel exfiltracao: volume enviado de um host interno para um
 * unico destino externo acima do limite no periodo.
 */
public final class DataExfiltrationDetector implements Detector {

    public static final String ID = "LA-013";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        Map<String, List<LogRecord>> byPair = context.bySource(LogSourceType.NETWORK_FLOW).stream()
                .filter(r -> r.bytesOut() != null && Ipv4.isPrivate(r.sourceIp())
                        && Ipv4.isExternal(r.destinationIp()))
                .collect(Collectors.groupingBy(r -> r.sourceIp() + " -> " + r.destinationIp(), TreeMap::new,
                        Collectors.toList()));
        List<AuditFinding> findings = new ArrayList<>();
        byPair.forEach((pair, flows) -> {
            long total = flows.stream().mapToLong(LogRecord::bytesOut).sum();
            if (total < context.settings().exfiltrationBytes()) {
                return;
            }
            LogRecord first = flows.getFirst();
            String src = first.sourceIp();
            String dst = first.destinationIp();
            boolean offHours = flows.stream().anyMatch(r -> context.isOffHours(r.timestamp()));
            findings.add(FindingBuilder.of(ID)
                    .title("Possivel exfiltracao de dados: " + humanBytes(total) + " para " + dst)
                    .category("Vazamento de dados")
                    .description("O host " + context.describeIp(src) + " enviou " + humanBytes(total) + " em "
                            + flows.size() + " fluxo(s) para o destino externo " + dst
                            + context.geoOf(dst).map(g -> " (" + g.label() + ")").orElse("")
                            + (offHours ? ", fora do horario comercial" : "") + ". Limite configurado: "
                            + humanBytes(context.settings().exfiltrationBytes()) + ". Havendo dado pessoal, avaliar "
                            + "comunicacao a ANPD (LGPD art. 48) e ao regulador.")
                    .likelihood(offHours ? 5 : 4)
                    .impact(context.impactOf(List.of(src), 5))
                    .mitre("T1048 Exfiltration Over Alternative Protocol", "Exfiltration")
                    .killChain("Acoes no objetivo (Actions on Objectives)")
                    .iso("A.8.12 Prevencao de vazamento de dados", "A.5.14 Transferencia de informacoes",
                            "A.5.24 Planejamento da gestao de incidentes")
                    .nist("DE.CM-01", "PR.DS-02", "RS.CO-02")
                    .recommendation("Bloquear o destino, preservar evidencias, acionar o plano de resposta a "
                            + "incidentes, implantar DLP/egress filtering e alertas de volume por host.")
                    .falsePositives("Backup em nuvem ou replicacao legitima para provedor contratado - manter lista "
                            + "de destinos autorizados.")
                    .evidence(flows)
                    .build());
        });
        return findings;
    }

    public static String humanBytes(long bytes) {
        if (bytes >= 1024L * 1024 * 1024) {
            return String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024 * 1024));
        }
        if (bytes >= 1024L * 1024) {
            return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024));
        }
        return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
    }
}
