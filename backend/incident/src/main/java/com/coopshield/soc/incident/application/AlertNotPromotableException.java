package com.coopshield.soc.incident.application;

/** Algum alerta nao pode ser promovido no estado atual. Mapeada para HTTP 409. */
public class AlertNotPromotableException extends RuntimeException {

    public AlertNotPromotableException(String message) {
        super(message);
    }
}
