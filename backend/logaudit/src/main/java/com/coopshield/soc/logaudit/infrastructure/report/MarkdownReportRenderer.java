package com.coopshield.soc.logaudit.infrastructure.report;

import com.coopshield.soc.logaudit.domain.model.ActionItem;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.ControlCoverage;
import com.coopshield.soc.logaudit.domain.model.Evidence;
import com.coopshield.soc.logaudit.domain.model.KeyRiskIndicator;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.domain.model.SourceSummary;
import com.coopshield.soc.logaudit.domain.model.TimelineEntry;
import com.coopshield.soc.logaudit.domain.model.UserActivity;

import java.util.List;

import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.dateTime;
import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.kriLabel;
import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.md;
import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.number;

/**
 * Relatorio em Markdown - versionavel em Git, colavel em wiki/ticket e
 * legivel no proprio GitHub.
 */
public final class MarkdownReportRenderer {

    public String render(LogAuditReport r) {
        String tz = r.timezone();
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(md(r.title())).append("\n\n");
        sb.append("> Relatório gerado automaticamente pelo CoopShield SOC. Dados sintéticos - ambiente educacional.\n\n");
        sb.append("| Campo | Valor |\n|---|---|\n");
        sb.append("| ID do relatório | `").append(r.reportId()).append("` |\n");
        sb.append("| Gerado em | ").append(dateTime(r.generatedAt(), tz)).append(" (").append(tz).append(") |\n");
        sb.append("| Gerado por | ").append(md(r.generatedBy())).append(" (gatilho: ").append(r.trigger()).append(") |\n");
        sb.append("| Período | ").append(dateTime(r.periodStart(), tz)).append(" a ")
                .append(dateTime(r.periodEnd(), tz)).append(" |\n");
        sb.append("| Volume | ").append(r.totalLines()).append(" linhas, ").append(r.parsedRecords())
                .append(" eventos, ").append(r.parseErrors()).append(" ilegíveis, ")
                .append(r.assetsInInventory()).append(" ativos no inventário |\n");
        sb.append("| **Risco global** | **").append(r.overallRiskLevel().label().toUpperCase()).append(" (")
                .append(r.overallRiskScore()).append("/100)** |\n\n");

        sb.append("## 1. Sumário executivo\n\n");
        r.executiveSummary().forEach(p -> sb.append(p).append("\n\n"));

        sb.append("## 2. Escopo e fontes\n\n| Fonte | Formato detectado | Linhas | Eventos | Erros |\n|---|---|---:|---:|---:|\n");
        for (SourceSummary s : r.sources()) {
            sb.append("| ").append(md(s.name())).append(" | ").append(md(s.detectedFormat())).append(" | ")
                    .append(s.totalLines()).append(" | ").append(s.parsedRecords()).append(" | ")
                    .append(s.parseErrors()).append(" |\n");
        }

        sb.append("\n## 3. Indicadores-chave de risco (KRIs)\n\n| KRI | Indicador | Valor | Limites (ambar/vermelho) | Status | Controle |\n|---|---|---:|---|---|---|\n");
        for (KeyRiskIndicator k : r.kris()) {
            sb.append("| ").append(k.id()).append(" | ").append(md(k.name())).append("<br><sub>")
                    .append(md(k.description())).append("</sub> | ").append(number(k.value())).append(' ')
                    .append(k.unit()).append(" | ").append(k.higherIsWorse() ? ">= " : "<= ")
                    .append(number(k.amberThreshold())).append(" / ").append(number(k.redThreshold())).append(" | ")
                    .append(kriLabel(k.status())).append(" | ").append(md(k.isoControl())).append(" |\n");
        }

        sb.append("\n## 4. Matriz de risco (probabilidade x impacto)\n\n| Prob. \\ Impacto | 1 | 2 | 3 | 4 | 5 |\n|---|---|---|---|---|---|\n");
        for (int l = 5; l >= 1; l--) {
            sb.append("| **").append(l).append("** |");
            for (int i = 1; i <= 5; i++) {
                int count = r.riskMatrix().get(l - 1).get(i - 1);
                sb.append(' ').append(count == 0 ? "." : "**" + count + "**").append(" |");
            }
            sb.append('\n');
        }

        sb.append("\n## 5. Achados\n\n");
        for (AuditFinding f : r.findings()) {
            sb.append("### ").append(f.id()).append(" - ").append(md(f.title())).append("\n\n");
            sb.append("| | |\n|---|---|\n");
            sb.append("| Nível | **").append(f.riskLevel().label()).append("** (P").append(f.likelihood()).append(" x I")
                    .append(f.impact()).append(" = ").append(f.riskScore()).append("/25) |\n");
            sb.append("| Categoria | ").append(md(f.category())).append(" |\n");
            sb.append("| MITRE ATT&CK | ").append(md(f.mitreTechnique())).append(" - ").append(md(f.mitreTactic())).append(" |\n");
            sb.append("| Cyber Kill Chain | ").append(md(f.killChainPhase())).append(" |\n");
            sb.append("| ISO/IEC 27001:2022 | ").append(md(String.join("; ", f.isoControls()))).append(" |\n");
            sb.append("| NIST CSF 2.0 | ").append(md(String.join(", ", f.nistCsf()))).append(" |\n");
            sb.append("| Usuários | ").append(md(join(f.affectedUsers()))).append(" |\n");
            sb.append("| IPs | ").append(md(join(f.affectedIps()))).append(" |\n");
            sb.append("| Ativos / MACs | ").append(md(join(f.affectedAssets()))).append(" |\n");
            sb.append("| Janela | ").append(dateTime(f.firstSeen(), tz)).append(" a ").append(dateTime(f.lastSeen(), tz)).append(" |\n\n");
            sb.append(md(f.description())).append("\n\n");
            sb.append("**Recomendação:** ").append(md(f.recommendation())).append("\n\n");
            sb.append("**Possíveis falsos positivos:** ").append(md(f.falsePositiveNotes())).append("\n\n");
            if (!f.evidence().isEmpty()) {
                sb.append("<details><summary>Evidências (").append(f.evidence().size()).append(" de ")
                        .append(f.evidenceCount()).append(")</summary>\n\n| Referência | Data/hora | Evento |\n|---|---|---|\n");
                for (Evidence e : f.evidence()) {
                    sb.append("| `").append(e.reference()).append("` | ").append(dateTime(e.timestamp(), tz))
                            .append(" | `").append(md(e.summary())).append("` |\n");
                }
                sb.append("\n</details>\n\n");
            }
        }

        sb.append("## 6. Plano de ação (5W2H)\n\n| ID | Achado | Prioridade | O que | Quem | Até quando | Como | Quanto | Status |\n|---|---|---|---|---|---|---|---|---|\n");
        for (ActionItem a : r.actionPlan()) {
            sb.append("| ").append(a.id()).append(" | ").append(a.findingId()).append(" | ").append(a.priority().label())
                    .append(" | ").append(md(a.what())).append(" | ").append(md(a.who())).append(" | ")
                    .append(a.when()).append(" | ").append(md(a.how())).append(" | ").append(md(a.howMuch()))
                    .append(" | ").append(a.status()).append(" |\n");
        }

        sb.append("\n## 7. Linha do tempo\n\n| Data/hora | Achado | Nível | Fase da Kill Chain | Evento |\n|---|---|---|---|---|\n");
        for (TimelineEntry t : r.timeline()) {
            sb.append("| ").append(dateTime(t.timestamp(), tz)).append(" | ").append(t.findingId()).append(" | ")
                    .append(t.level().label()).append(" | ").append(md(t.killChainPhase())).append(" | ")
                    .append(md(t.summary())).append(" |\n");
        }

        sb.append("\n## 8. Atividade por usuário\n\n| Usuário | ID | Logins OK | Falhas | Fora do horário | IPs | MACs | Locais | Achados |\n|---|---|---:|---:|---:|---|---|---|---:|\n");
        for (UserActivity u : r.userActivity()) {
            sb.append("| ").append(md(u.userName())).append(" | ").append(md(u.userId())).append(" | ")
                    .append(u.successfulLogins()).append(" | ").append(u.failedLogins()).append(" | ")
                    .append(u.offHoursLogins()).append(" | ").append(md(join(u.sourceIps()))).append(" | ")
                    .append(md(join(u.macAddresses()))).append(" | ").append(md(join(u.locations()))).append(" | ")
                    .append(u.findingCount()).append(" |\n");
        }

        sb.append("\n## 9. Visão de rede\n\n");
        sb.append("- Conexões permitidas: ").append(r.networkSummary().allowedConnections())
                .append(" | bloqueadas: ").append(r.networkSummary().deniedConnections()).append('\n');
        sb.append("- Protocolos: ").append(counts(r.networkSummary().transports())).append('\n');
        sb.append("- Portas de destino mais acessadas: ").append(counts(r.networkSummary().topDestinationPorts())).append('\n');
        sb.append("- Origens mais bloqueadas: ").append(counts(r.networkSummary().topDeniedSources())).append('\n');
        sb.append("- VLANs observadas: ").append(counts(r.networkSummary().vlans())).append('\n');

        sb.append("\n## 10. Cobertura de controles ISO/IEC 27001:2022\n\n| Controle | Achados |\n|---|---|\n");
        for (ControlCoverage c : r.controlCoverage()) {
            sb.append("| ").append(md(c.control())).append(" | ").append(String.join(", ", c.findingIds())).append(" |\n");
        }
        sb.append("\n---\nEvidências completas: exportações `records.csv` (planilha) e `records.ndjson` (ECS, para SIEM).\n");
        return sb.toString();
    }

    private static String join(List<String> values) {
        return values.isEmpty() ? "-" : String.join(", ", values);
    }

    private static String counts(List<com.coopshield.soc.logaudit.domain.model.NetworkSummary.Count> counts) {
        return counts.isEmpty() ? "-" : String.join(", ", counts.stream().map(c -> c.key() + " (" + c.value() + ")").toList());
    }
}
