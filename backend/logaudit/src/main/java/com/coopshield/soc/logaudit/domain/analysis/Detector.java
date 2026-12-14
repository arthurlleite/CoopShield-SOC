package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.model.AuditFinding;

import java.util.List;

/**
 * Detector de auditoria: funcao pura sobre o conjunto de logs que devolve
 * zero ou mais achados explicaveis. Nao acessa banco, rede ou relogio.
 */
public interface Detector {

    /** Identificador estavel (LA-001...), usado no relatorio e no plano de acao. */
    String id();

    List<AuditFinding> detect(AnalysisContext context);
}
