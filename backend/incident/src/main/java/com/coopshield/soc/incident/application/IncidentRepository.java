package com.coopshield.soc.incident.application;

import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.IncidentStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de persistencia de incidentes. {@link #save} aplica controle de
 * concorrencia otimista e lanca {@link ConcurrentIncidentUpdateException}
 * quando o incidente mudou desde a leitura.
 */
public interface IncidentRepository {

    Incident save(Incident incident);

    Optional<Incident> findById(UUID incidentId);

    /** Filtros nulos sao ignorados; ordenado do mais recente para o mais antigo. */
    List<Incident> search(IncidentStatus status, IncidentSeverity severity, int limit);

    List<Incident> findAll();
}
