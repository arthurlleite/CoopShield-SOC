package com.coopshield.soc.logaudit.domain.model;

import java.time.LocalDate;

/**
 * Item do plano de acao no formato 5W2H, ligado ao achado que o originou.
 *
 * @param what     o que fazer
 * @param why      por que (risco tratado)
 * @param who      area responsavel
 * @param where    ativos/escopo
 * @param when     prazo, derivado do nivel de risco
 * @param how      como executar
 * @param howMuch  esforco estimado
 * @param status   status inicial do acompanhamento
 */
public record ActionItem(
        String id,
        String findingId,
        RiskLevel priority,
        String what,
        String why,
        String who,
        String where,
        LocalDate when,
        String how,
        String howMuch,
        String status
) {
}
