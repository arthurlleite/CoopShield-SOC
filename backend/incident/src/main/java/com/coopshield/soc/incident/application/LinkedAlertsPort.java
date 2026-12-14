package com.coopshield.soc.incident.application;

import com.coopshield.soc.incident.domain.AlertSnapshot;

import java.util.List;
import java.util.UUID;

/**
 * Porta de saida para o modulo {@code alert}. Mantem o dominio e a
 * aplicacao de {@code incident} livres dos tipos de {@code alert}: apenas o
 * adaptador de infraestrutura conhece {@code AlertService} (ver
 * docs/adr/ADR-017-alertas-incidentes-playbooks.md). O adaptador traduz as
 * excecoes de {@code alert} para {@link LinkedAlertNotFoundException} e
 * {@link AlertNotPromotableException}.
 */
public interface LinkedAlertsPort {

    /** Valida, sem alterar, que todos os alertas existem e podem ser promovidos. */
    List<AlertSnapshot> loadForEscalation(List<UUID> alertIds);

    void escalate(List<UUID> alertIds, UUID incidentId, String actor);

    void resolve(List<UUID> alertIds, UUID incidentId, String actor);

    List<AlertSnapshot> findAll();
}
