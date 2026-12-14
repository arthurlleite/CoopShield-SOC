package com.coopshield.soc.dataprotection.application;

import java.time.Instant;
import java.util.List;

/**
 * Porta de saida do historico de solicitacoes de destokenizacao (colecao
 * {@code detokenization_requests}), complementar a trilha geral de
 * auditoria (AuditPort): permite ao auditor revisar as destokenizacoes sem
 * que este modulo leia a colecao de outro modulo.
 */
public interface DetokenizationRequestLog {

    void record(DetokenizationRecord record);

    /** Tentativas do ator desde {@code since}, sem contar as ja barradas pelo proprio limite. */
    long countAttemptsSince(String actor, Instant since);

    /** Mais recentes primeiro; {@code actor} nulo nao filtra. */
    List<DetokenizationRecord> findRecent(String actor, int limit);
}
