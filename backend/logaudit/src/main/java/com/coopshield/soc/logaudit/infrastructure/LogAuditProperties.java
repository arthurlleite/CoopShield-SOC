package com.coopshield.soc.logaudit.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuracao da auditoria automatizada de logs ({@code coopshield.logaudit.*}).
 *
 * @param maxTotalChars limite de caracteres somados das fontes de uma auditoria
 * @param schedule      execucao periodica automatica a partir de uma pasta de entrada
 */
@ConfigurationProperties(prefix = "coopshield.logaudit")
public record LogAuditProperties(Long maxTotalChars, Schedule schedule) {

    public LogAuditProperties {
        if (maxTotalChars == null || maxTotalChars <= 0) {
            maxTotalChars = 20L * 1024 * 1024;
        }
        if (schedule == null) {
            schedule = new Schedule(false, null, null, null, null);
        }
    }

    /**
     * @param enabled   liga o job agendado
     * @param cron      expressao cron do Spring (padrao: todo dia as 06:00)
     * @param inboxDir  pasta monitorada: cada arquivo .log/.jsonl/.ndjson/.csv entra na proxima auditoria
     * @param outboxDir onde cada execucao grava o pacote do relatorio (HTML, MD, JSON, CSV, NDJSON)
     * @param archiveDir para onde os arquivos auditados sao movidos (evita auditar duas vezes)
     */
    public record Schedule(boolean enabled, String cron, String inboxDir, String outboxDir, String archiveDir) {
    }
}
