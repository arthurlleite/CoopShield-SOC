package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.analysis.Ipv4;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.util.List;
import java.util.stream.Collectors;

/**
 * LA-011 - Falha de segregacao: trafego PERMITIDO de uma VLAN nao confiavel
 * (ex.: convidados) para enderecos internos de outras redes.
 */
public final class VlanSegregationDetector implements Detector {

    public static final String ID = "LA-011";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        List<LogRecord> violations = context.records().stream()
                .filter(r -> AnalysisContext.CONNECTION_ALLOWED.equals(r.action()))
                .filter(r -> r.vlanId() != null && context.settings().untrustedVlans().contains(r.vlanId()))
                .filter(r -> Ipv4.isPrivate(r.destinationIp()))
                .filter(r -> context.assetByIp(r.destinationIp()).map(a -> !r.vlanId().equals(a.vlanId()))
                        .orElse(true))
                .toList();
        if (violations.isEmpty()) {
            return List.of();
        }
        String targets = violations.stream()
                .map(r -> context.describeIp(r.destinationIp()) + ":" + r.destinationPort())
                .distinct().collect(Collectors.joining(", "));
        List<String> dsts = violations.stream().map(LogRecord::destinationIp).distinct().toList();
        return List.of(FindingBuilder.of(ID)
                .title("Falha de segregação: VLAN não confiável alcança a rede interna")
                .category("Segurança de rede e perímetro")
                .description(violations.size() + " conexão(oes) permitida(s) a partir da(s) VLAN(s) "
                        + context.settings().untrustedVlans() + " para " + targets
                        + ". A rede de convidados nunca deveria alcancar servidores internos.")
                .likelihood(4)
                .impact(context.impactOf(dsts, 4))
                .mitre("T1599 Network Boundary Bridging", "Defense Evasion")
                .killChain("Entrega (Delivery)")
                .iso("A.8.22 Segregação de redes", "A.8.20 Segurança de redes",
                        "A.8.21 Segurança dos serviços de rede")
                .nist("PR.IR-01", "PR.PS-01")
                .recommendation("Corrigir a ACL inter-VLAN (negar por padrão a partir da VLAN de convidados), "
                        + "revisar regras com auditoria de firewall e validar com teste de segmentação.")
                .falsePositives("Serviço explicitamente publicado para convidados (ex.: portal captive) - deve "
                        + "estar documentado.")
                .evidence(violations)
                .build());
    }
}
