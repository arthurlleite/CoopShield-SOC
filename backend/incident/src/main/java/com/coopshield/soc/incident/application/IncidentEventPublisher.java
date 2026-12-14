package com.coopshield.soc.incident.application;

/** Porta de saida para o topico {@code security.incidents}. */
public interface IncidentEventPublisher {

    void publish(IncidentEvent event);
}
