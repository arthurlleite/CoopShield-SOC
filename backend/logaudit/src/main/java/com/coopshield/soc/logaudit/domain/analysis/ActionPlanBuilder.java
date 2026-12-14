package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.model.ActionItem;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.RiskLevel;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Transforma achados em plano de acao 5W2H. O prazo ("when") vem do nivel de
 * risco (SLA de tratamento) e o responsavel ("who") da natureza do controle -
 * ambos documentados em ADR-016, para que o acompanhamento seja objetivo.
 */
public final class ActionPlanBuilder {

    /** Prazo de tratamento por nivel de risco, em dias corridos. */
    static final Map<RiskLevel, Integer> SLA_DAYS = Map.of(
            RiskLevel.CRITICAL, 1,
            RiskLevel.HIGH, 7,
            RiskLevel.MEDIUM, 30,
            RiskLevel.LOW, 90);

    private record Playbook(String who, String how, String howMuch) {
    }

    private static final Map<String, Playbook> PLAYBOOKS = Map.ofEntries(
            Map.entry("LA-001", new Playbook("IAM + SOC",
                    "1) Revogar sessoes e tokens; 2) redefinir senha; 3) habilitar MFA FIDO2; 4) revisar acoes pos-login.",
                    "Baixo (horas)")),
            Map.entry("LA-002", new Playbook("SOC + Infraestrutura de Rede",
                    "1) Bloquear IP no firewall/WAF; 2) rate limit por IP no IdP; 3) bloquear senhas vazadas.",
                    "Baixo (horas)")),
            Map.entry("LA-003", new Playbook("Infraestrutura de Rede",
                    "1) Bloquear a origem no IPS; 2) revisar portas expostas; 3) agendar varredura de vulnerabilidades.",
                    "Baixo (horas)")),
            Map.entry("LA-004", new Playbook("Infraestrutura de Rede + Arquitetura de Seguranca",
                    "1) Remover NAT/regra publica; 2) publicar via VPN+MFA ou ZTNA; 3) bastion com PAM e gravacao.",
                    "Medio (dias)")),
            Map.entry("LA-005", new Playbook("IAM + SOC",
                    "1) Validar com o usuario; 2) revogar sessoes; 3) acesso condicional por geolocalizacao.",
                    "Baixo (horas)")),
            Map.entry("LA-006", new Playbook("Gestores de area + IAM",
                    "1) Validar cada acesso com o gestor; 2) restringir horario por perfil; 3) alerta em tempo real.",
                    "Baixo (dias)")),
            Map.entry("LA-007", new Playbook("IAM + Governanca de Acessos",
                    "1) Reverter concessoes sem chamado; 2) fluxo de aprovacao IGA/PAM; 3) recertificacao trimestral.",
                    "Medio (semanas)")),
            Map.entry("LA-008", new Playbook("SOC + Resposta a Incidentes",
                    "1) Preservar evidencias; 2) abrir incidente; 3) envio de logs para SIEM imutavel (WORM).",
                    "Medio (dias)")),
            Map.entry("LA-009", new Playbook("Infraestrutura de Rede",
                    "1) Localizar porta do MAC divergente; 2) DHCP snooping + DAI; 3) port security.",
                    "Medio (dias)")),
            Map.entry("LA-010", new Playbook("Gestao de Ativos + Infraestrutura de Rede",
                    "1) Identificar e remover dispositivos; 2) conciliar CMDB x DHCP; 3) NAC/802.1X.",
                    "Alto (semanas)")),
            Map.entry("LA-011", new Playbook("Infraestrutura de Rede",
                    "1) Corrigir ACL inter-VLAN (deny by default); 2) teste de segmentacao; 3) revisao de regras.",
                    "Baixo (dias)")),
            Map.entry("LA-012", new Playbook("SOC + Infraestrutura de Rede",
                    "1) Isolar host de origem (EDR); 2) bloquear SMB/RDP entre estacoes; 3) jump server obrigatorio.",
                    "Medio (dias)")),
            Map.entry("LA-013", new Playbook("SOC + Resposta a Incidentes + DPO",
                    "1) Bloquear destino; 2) preservar evidencias; 3) avaliar notificacao LGPD/regulador; 4) DLP.",
                    "Alto (semanas)")),
            Map.entry("LA-014", new Playbook("Engenharia de SIEM/Logs",
                    "1) Corrigir parser/coletor; 2) monitorar taxa de parsing; 3) alerta de fonte silenciosa.",
                    "Baixo (dias)")));

    public List<ActionItem> build(List<AuditFinding> findings, LocalDate reportDate) {
        List<ActionItem> plan = new ArrayList<>();
        int sequence = 1;
        for (AuditFinding finding : findings) {
            Playbook playbook = PLAYBOOKS.getOrDefault(finding.detectorId(),
                    new Playbook("Seguranca da Informacao", finding.recommendation(), "A estimar"));
            RiskLevel level = finding.riskLevel();
            String where = String.join(", ", concat(finding.affectedAssets(), finding.affectedIps()));
            plan.add(new ActionItem(
                    String.format("AP-%02d", sequence++),
                    finding.id(),
                    level,
                    finding.recommendation(),
                    finding.title() + " (risco " + level.label() + ", " + finding.riskScore() + "/25)",
                    playbook.who(),
                    where.isBlank() ? "Ambiente auditado" : abbreviate(where, 240),
                    reportDate.plusDays(SLA_DAYS.get(level)),
                    playbook.how(),
                    playbook.howMuch(),
                    "ABERTO"));
        }
        return plan;
    }

    private static List<String> concat(List<String> a, List<String> b) {
        List<String> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }

    private static String abbreviate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
