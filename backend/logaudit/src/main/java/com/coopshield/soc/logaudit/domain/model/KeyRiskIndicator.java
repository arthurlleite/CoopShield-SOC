package com.coopshield.soc.logaudit.domain.model;

/**
 * Indicador-chave de risco (KRI) calculado sobre os logs auditados. Os
 * limites de alerta (ambar) e critico (vermelho) sao explicitos para que o
 * semaforo seja reproduzivel e auditavel.
 *
 * @param higherIsWorse se {@code true}, valores acima dos limites pioram o status
 */
public record KeyRiskIndicator(
        String id,
        String name,
        String description,
        double value,
        String unit,
        double amberThreshold,
        double redThreshold,
        boolean higherIsWorse,
        KriStatus status,
        String isoControl
) {

    public static KeyRiskIndicator of(String id, String name, String description, double value, String unit,
                                      double amberThreshold, double redThreshold, boolean higherIsWorse,
                                      String isoControl) {
        return new KeyRiskIndicator(id, name, description, value, unit, amberThreshold, redThreshold,
                higherIsWorse, statusFor(value, amberThreshold, redThreshold, higherIsWorse), isoControl);
    }

    static KriStatus statusFor(double value, double amber, double red, boolean higherIsWorse) {
        if (higherIsWorse) {
            return value >= red ? KriStatus.RED : value >= amber ? KriStatus.AMBER : KriStatus.GREEN;
        }
        return value <= red ? KriStatus.RED : value <= amber ? KriStatus.AMBER : KriStatus.GREEN;
    }
}
