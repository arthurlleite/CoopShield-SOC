package com.coopshield.soc.alert.application;

/**
 * O alerta foi alterado por outra requisicao entre a leitura e a escrita
 * (controle de concorrencia otimista). Mapeada para HTTP 409: o cliente deve
 * recarregar o alerta e decidir novamente.
 */
public class ConcurrentAlertUpdateException extends RuntimeException {

    public ConcurrentAlertUpdateException(String message, Throwable cause) {
        super(message, cause);
    }
}
