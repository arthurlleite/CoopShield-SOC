package com.coopshield.soc.logaudit.infrastructure.report;

import com.coopshield.soc.logaudit.domain.model.ActionItem;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.ControlCoverage;
import com.coopshield.soc.logaudit.domain.model.Evidence;
import com.coopshield.soc.logaudit.domain.model.KeyRiskIndicator;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.domain.model.NetworkSummary;
import com.coopshield.soc.logaudit.domain.model.RiskLevel;
import com.coopshield.soc.logaudit.domain.model.SourceSummary;
import com.coopshield.soc.logaudit.domain.model.TimelineEntry;
import com.coopshield.soc.logaudit.domain.model.UserActivity;

import java.util.List;

import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.dateTime;
import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.html;
import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.kriColor;
import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.kriLabel;
import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.levelColor;
import static com.coopshield.soc.logaudit.infrastructure.report.ReportFormat.number;

/**
 * Relatorio HTML autocontido (sem JavaScript nem recurso externo), pronto
 * para enviar ao comite de riscos ou imprimir em PDF pelo navegador. Todo
 * texto vindo dos logs passa por escape HTML.
 */
public final class HtmlReportRenderer {

    private static final String CSS = """
            :root{--ink:#0f172a;--muted:#475569;--line:#e2e8f0;--bg:#f8fafc;--accent:#0e7490}
            *{box-sizing:border-box}body{margin:0;font:14px/1.55 system-ui,'Segoe UI',Roboto,Arial,sans-serif;color:var(--ink);background:var(--bg)}
            header{background:linear-gradient(135deg,#020617,#0c4a6e 60%,#0e7490);color:#fff;padding:40px 48px}
            header h1{margin:0 0 6px;font-size:26px}header p{margin:0;opacity:.85}
            .meta{display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:12px;margin-top:24px}
            .meta div{background:rgba(255,255,255,.08);border:1px solid rgba(255,255,255,.18);border-radius:10px;padding:10px 12px}
            .meta b{display:block;font-size:11px;text-transform:uppercase;letter-spacing:.06em;opacity:.75}
            main{max-width:1180px;margin:0 auto;padding:28px 32px 60px}
            section{background:#fff;border:1px solid var(--line);border-radius:14px;padding:22px 26px;margin:0 0 20px;break-inside:avoid-page}
            h2{margin:0 0 14px;font-size:18px;color:var(--accent)}h3{margin:0;font-size:15px}
            table{width:100%;border-collapse:collapse;font-size:12.5px}th,td{border-bottom:1px solid var(--line);padding:7px 8px;text-align:left;vertical-align:top}
            th{background:#f1f5f9;font-weight:600}td.n{text-align:right;font-variant-numeric:tabular-nums}
            .pill{display:inline-block;padding:2px 10px;border-radius:999px;color:#fff;font-weight:600;font-size:11.5px}
            .score{font-size:44px;font-weight:800;line-height:1}
            .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(230px,1fr));gap:12px}
            .kri{border:1px solid var(--line);border-left:6px solid;border-radius:10px;padding:10px 12px}
            .kri b{font-size:22px}.kri small{display:block;color:var(--muted)}
            .matrix{display:grid;grid-template-columns:90px repeat(5,1fr);gap:4px;max-width:520px}
            .matrix div{padding:10px 0;text-align:center;border-radius:6px;font-weight:700}
            .finding{border:1px solid var(--line);border-left:6px solid;border-radius:12px;padding:16px 18px;margin:12px 0}
            .finding .tags{display:flex;flex-wrap:wrap;gap:6px;margin:8px 0}.tag{background:#f1f5f9;border-radius:6px;padding:2px 8px;font-size:11.5px}
            code,.mono{font-family:ui-monospace,Consolas,monospace;font-size:11.5px}
            details summary{cursor:pointer;color:var(--accent);font-weight:600;margin-top:8px}
            .muted{color:var(--muted)}footer{text-align:center;color:var(--muted);font-size:12px;padding:20px}
            @media print{body{background:#fff}header{-webkit-print-color-adjust:exact;print-color-adjust:exact}section{border:none;padding:8px 0}}
            """;

    public String render(LogAuditReport r) {
        String tz = r.timezone();
        StringBuilder sb = new StringBuilder(64 * 1024);
        sb.append("<!DOCTYPE html><html lang=\"pt-BR\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>").append(html(r.title())).append("</title><style>").append(CSS).append("</style></head><body>");

        sb.append("<header><p>CoopShield SOC &middot; Auditoria automatizada de logs</p><h1>").append(html(r.title()))
                .append("</h1><p>Dados sintéticos &mdash; ambiente educacional</p><div class=\"meta\">");
        meta(sb, "Período", dateTime(r.periodStart(), tz) + " a " + dateTime(r.periodEnd(), tz));
        meta(sb, "Gerado em", dateTime(r.generatedAt(), tz) + " (" + tz + ")");
        meta(sb, "Gerado por", r.generatedBy() + " / " + r.trigger());
        meta(sb, "Volume", r.parsedRecords() + " eventos de " + r.totalLines() + " linhas");
        meta(sb, "ID", r.reportId());
        sb.append("</div></header><main>");

        // Sumario executivo
        sb.append("<section><h2>1. Sumário executivo</h2><div style=\"display:flex;gap:28px;align-items:center;flex-wrap:wrap\">")
                .append("<div><div class=\"score\" style=\"color:").append(levelColor(r.overallRiskLevel())).append("\">")
                .append(r.overallRiskScore()).append("<span style=\"font-size:18px\">/100</span></div>")
                .append(pill(r.overallRiskLevel(), "Risco global " + r.overallRiskLevel().label())).append("</div><div style=\"flex:1;min-width:280px\">");
        r.executiveSummary().forEach(p -> sb.append("<p>").append(html(p)).append("</p>"));
        sb.append("</div></div></section>");

        // KRIs
        sb.append("<section><h2>2. Indicadores-chave de risco (KRIs)</h2><div class=\"grid\">");
        for (KeyRiskIndicator k : r.kris()) {
            sb.append("<div class=\"kri\" style=\"border-left-color:").append(kriColor(k.status())).append("\">")
                    .append("<small>").append(k.id()).append(" &middot; ").append(html(k.isoControl())).append("</small>")
                    .append("<div>").append(html(k.name())).append("</div><b style=\"color:").append(kriColor(k.status()))
                    .append("\">").append(number(k.value())).append(" ").append(html(k.unit())).append("</b>")
                    .append("<small>").append(kriLabel(k.status())).append(" &middot; limites ")
                    .append(k.higherIsWorse() ? "&ge; " : "&le; ").append(number(k.amberThreshold())).append(" / ")
                    .append(number(k.redThreshold())).append("</small><small>").append(html(k.description()))
                    .append("</small></div>");
        }
        sb.append("</div></section>");

        // Matriz
        sb.append("<section><h2>3. Matriz de risco 5x5 (ISO/IEC 27005)</h2><div class=\"matrix\"><div></div>");
        for (int i = 1; i <= 5; i++) {
            sb.append("<div class=\"muted\">Impacto ").append(i).append("</div>");
        }
        for (int l = 5; l >= 1; l--) {
            sb.append("<div class=\"muted\">Prob. ").append(l).append("</div>");
            for (int i = 1; i <= 5; i++) {
                int count = r.riskMatrix().get(l - 1).get(i - 1);
                RiskLevel cell = RiskLevel.fromMatrixScore(l * i);
                sb.append("<div style=\"background:").append(levelColor(cell)).append(count == 0 ? "33" : "")
                        .append(";color:").append(count == 0 ? "#334155" : "#fff").append("\">")
                        .append(count == 0 ? "&middot;" : count).append("</div>");
            }
        }
        sb.append("</div></section>");

        // Achados
        sb.append("<section><h2>4. Achados (").append(r.findings().size()).append(")</h2>");
        for (AuditFinding f : r.findings()) {
            sb.append("<div class=\"finding\" style=\"border-left-color:").append(levelColor(f.riskLevel())).append("\">")
                    .append("<h3>").append(f.id()).append(" &middot; ").append(html(f.title())).append(" ")
                    .append(pill(f.riskLevel(), f.riskLevel().label() + " " + f.riskScore() + "/25")).append("</h3>")
                    .append("<div class=\"tags\">")
                    .append(tag("MITRE " + f.mitreTechnique())).append(tag(f.mitreTactic()))
                    .append(tag("Kill Chain: " + f.killChainPhase())).append(tag("P" + f.likelihood() + " x I" + f.impact()));
            f.isoControls().forEach(c -> sb.append(tag("ISO " + c)));
            f.nistCsf().forEach(c -> sb.append(tag("NIST " + c)));
            sb.append("</div><p>").append(html(f.description())).append("</p>")
                    .append("<p><b>Recomendação:</b> ").append(html(f.recommendation())).append("</p>")
                    .append("<p class=\"muted\"><b>Possíveis falsos positivos:</b> ").append(html(f.falsePositiveNotes())).append("</p>")
                    .append("<table><tr><th>Usuários</th><th>IPs</th><th>Ativos / MACs</th><th>Janela</th></tr><tr><td>")
                    .append(html(join(f.affectedUsers()))).append("</td><td class=\"mono\">").append(html(join(f.affectedIps())))
                    .append("</td><td class=\"mono\">").append(html(join(f.affectedAssets()))).append("</td><td>")
                    .append(dateTime(f.firstSeen(), tz)).append("<br>").append(dateTime(f.lastSeen(), tz)).append("</td></tr></table>");
            if (!f.evidence().isEmpty()) {
                sb.append("<details><summary>Evidências (").append(f.evidence().size()).append(" de ").append(f.evidenceCount())
                        .append(")</summary><table><tr><th>Referência</th><th>Data/hora</th><th>Evento</th></tr>");
                for (Evidence e : f.evidence()) {
                    sb.append("<tr><td class=\"mono\">").append(html(e.reference())).append("</td><td>")
                            .append(dateTime(e.timestamp(), tz)).append("</td><td class=\"mono\">").append(html(e.summary()))
                            .append("</td></tr>");
                }
                sb.append("</table></details>");
            }
            sb.append("</div>");
        }
        sb.append("</section>");

        // Plano de acao
        sb.append("<section><h2>5. Plano de ação 5W2H</h2><table><tr><th>ID</th><th>Achado</th><th>Prioridade</th>")
                .append("<th>O que</th><th>Quem</th><th>Até quando</th><th>Como</th><th>Quanto</th><th>Status</th></tr>");
        for (ActionItem a : r.actionPlan()) {
            sb.append("<tr><td>").append(a.id()).append("</td><td>").append(a.findingId()).append("</td><td>")
                    .append(pill(a.priority(), a.priority().label())).append("</td><td>").append(html(a.what()))
                    .append("</td><td>").append(html(a.who())).append("</td><td>").append(a.when()).append("</td><td>")
                    .append(html(a.how())).append("</td><td>").append(html(a.howMuch())).append("</td><td>")
                    .append(a.status()).append("</td></tr>");
        }
        sb.append("</table></section>");

        // Linha do tempo
        sb.append("<section><h2>6. Linha do tempo (anatomia do ataque)</h2><table><tr><th>Data/hora</th><th>Achado</th>")
                .append("<th>Nível</th><th>Fase da Kill Chain</th><th>Evento</th></tr>");
        for (TimelineEntry t : r.timeline()) {
            sb.append("<tr><td>").append(dateTime(t.timestamp(), tz)).append("</td><td>").append(t.findingId())
                    .append("</td><td>").append(pill(t.level(), t.level().label())).append("</td><td>")
                    .append(html(t.killChainPhase())).append("</td><td>").append(html(t.summary())).append("</td></tr>");
        }
        sb.append("</table></section>");

        // Usuarios
        sb.append("<section><h2>7. Quem, quando, de onde: atividade por usuário</h2><table><tr><th>Usuário</th><th>ID</th>")
                .append("<th>Logins OK</th><th>Falhas</th><th>Fora do horário</th><th>IPs</th><th>MACs</th><th>Locais</th>")
                .append("<th>Primeiro / último</th><th>Achados</th></tr>");
        for (UserActivity u : r.userActivity()) {
            sb.append("<tr><td>").append(html(u.userName())).append("</td><td class=\"mono\">").append(html(u.userId()))
                    .append("</td><td class=\"n\">").append(u.successfulLogins()).append("</td><td class=\"n\">")
                    .append(u.failedLogins()).append("</td><td class=\"n\">").append(u.offHoursLogins())
                    .append("</td><td class=\"mono\">").append(html(join(u.sourceIps()))).append("</td><td class=\"mono\">")
                    .append(html(join(u.macAddresses()))).append("</td><td>").append(html(join(u.locations())))
                    .append("</td><td>").append(dateTime(u.firstSeen(), tz)).append("<br>").append(dateTime(u.lastSeen(), tz))
                    .append("</td><td class=\"n\">").append(u.findingCount()).append("</td></tr>");
        }
        sb.append("</table></section>");

        // Rede
        NetworkSummary n = r.networkSummary();
        sb.append("<section><h2>8. Visão de rede (camadas 2 a 4)</h2><p>Conexões permitidas: <b>").append(n.allowedConnections())
                .append("</b> &middot; bloqueadas: <b>").append(n.deniedConnections()).append("</b></p><div class=\"grid\">");
        countTable(sb, "Protocolos", n.transports());
        countTable(sb, "Portas de destino", n.topDestinationPorts());
        countTable(sb, "Origens mais bloqueadas", n.topDeniedSources());
        countTable(sb, "VLANs", n.vlans());
        sb.append("</div></section>");

        // Escopo e controles
        sb.append("<section><h2>9. Escopo, fontes e controles</h2><table><tr><th>Fonte</th><th>Formato</th><th>Linhas</th>")
                .append("<th>Eventos</th><th>Erros</th></tr>");
        for (SourceSummary s : r.sources()) {
            sb.append("<tr><td class=\"mono\">").append(html(s.name())).append("</td><td>").append(html(s.detectedFormat()))
                    .append("</td><td class=\"n\">").append(s.totalLines()).append("</td><td class=\"n\">")
                    .append(s.parsedRecords()).append("</td><td class=\"n\">").append(s.parseErrors()).append("</td></tr>");
        }
        sb.append("</table><h3 style=\"margin-top:18px\">Controles ISO/IEC 27001:2022 tocados pelos achados</h3><table>")
                .append("<tr><th>Controle</th><th>Achados</th></tr>");
        for (ControlCoverage c : r.controlCoverage()) {
            sb.append("<tr><td>").append(html(c.control())).append("</td><td>").append(String.join(", ", c.findingIds()))
                    .append("</td></tr>");
        }
        sb.append("</table></section></main><footer>CoopShield SOC &middot; relatório gerado automaticamente &middot; ")
                .append("evidências completas em records.csv e records.ndjson (ECS)</footer></body></html>");
        return sb.toString();
    }

    private static void meta(StringBuilder sb, String label, String value) {
        sb.append("<div><b>").append(label).append("</b>").append(html(value)).append("</div>");
    }

    private static String pill(RiskLevel level, String text) {
        return "<span class=\"pill\" style=\"background:" + levelColor(level) + "\">" + html(text) + "</span>";
    }

    private static String tag(String text) {
        return "<span class=\"tag\">" + html(text) + "</span>";
    }

    private static void countTable(StringBuilder sb, String title, List<NetworkSummary.Count> counts) {
        sb.append("<div><h3>").append(title).append("</h3><table>");
        for (NetworkSummary.Count c : counts) {
            sb.append("<tr><td class=\"mono\">").append(html(c.key())).append("</td><td class=\"n\">").append(c.value())
                    .append("</td></tr>");
        }
        sb.append("</table></div>");
    }

    private static String join(List<String> values) {
        return values.isEmpty() ? "-" : String.join(", ", values);
    }
}
