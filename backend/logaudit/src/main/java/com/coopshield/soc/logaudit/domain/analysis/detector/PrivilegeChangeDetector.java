package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * LA-007 - Concessao de privilegio ou criacao de conta. Mais grave quando
 * feita por conta de servico ou fora do horario (fora de um processo de
 * mudanca aprovado).
 */
public final class PrivilegeChangeDetector implements Detector {

    public static final String ID = "LA-007";
    private static final Set<String> ACTIONS = Set.of("privilege-grant", "group-membership-add", "account-created");

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        List<LogRecord> changes = context.records().stream()
                .filter(r -> ACTIONS.contains(r.action()))
                .toList();
        if (changes.isEmpty()) {
            return List.of();
        }
        boolean suspicious = changes.stream().anyMatch(r -> context.isServiceAccount(r.userName())
                || context.isOffHours(r.timestamp()));
        String detail = changes.stream()
                .map(r -> r.userName() + " -> " + r.targetUserName() + " (" + r.action()
                        + (r.message() != null ? ": " + r.message() : "") + ")")
                .collect(Collectors.joining("; "));
        return List.of(FindingBuilder.of(ID)
                .title(suspicious ? "Escalonamento de privilegio suspeito" : "Alteracoes de privilegio no periodo")
                .category("Gestao de identidades e privilegios")
                .description(changes.size() + " alteracao(oes) de privilegio/conta: " + detail + "."
                        + (suspicious ? " Ao menos uma foi feita por conta de servico ou fora do horario, sem "
                        + "evidencia de mudanca aprovada." : ""))
                .likelihood(suspicious ? 4 : 2)
                .impact(5)
                .mitre("T1098 Account Manipulation", "Persistence / Privilege Escalation")
                .killChain("Instalacao (Installation)")
                .iso("A.8.2 Direitos de acesso privilegiado", "A.5.18 Direitos de acesso",
                        "A.8.32 Gestao de mudancas")
                .nist("PR.AA-05", "DE.CM-03")
                .recommendation("Reverter concessoes sem chamado aprovado, exigir fluxo de aprovacao (IGA/PAM) "
                        + "para grupos privilegiados, impedir login interativo de contas de servico e fazer "
                        + "recertificacao periodica de acessos.")
                .falsePositives("Concessao legitima vinculada a GMUD/chamado aprovado.")
                .evidence(changes)
                .build());
    }
}
