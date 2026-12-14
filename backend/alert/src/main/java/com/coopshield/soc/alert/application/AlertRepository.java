package com.coopshield.soc.alert.application;

import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.alert.domain.AlertStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de persistencia de alertas. A idempotencia da criacao (RNF-11) e
 * garantida por um indice unico em {@code matchId}: {@link #insertIfAbsent}
 * retorna {@code false} quando outro alerta para a mesma correspondencia ja
 * existe. {@link #save} aplica controle de concorrencia otimista e lanca
 * {@link ConcurrentAlertUpdateException} se o alerta mudou desde a leitura.
 */
public interface AlertRepository {

    boolean insertIfAbsent(Alert alert);

    Alert save(Alert alert);

    Optional<Alert> findById(UUID alertId);

    Optional<Alert> findByMatchId(UUID matchId);

    List<Alert> findByIds(Collection<UUID> alertIds);

    /** Filtros nulos sao ignorados; ordenado do mais recente para o mais antigo. */
    List<Alert> search(AlertStatus status, AlertSeverity severity, int limit);

    List<Alert> findAll();
}
