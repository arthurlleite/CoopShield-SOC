package com.coopshield.soc.alert.infrastructure.mongo;

import com.coopshield.soc.alert.domain.AlertRiskFactor;

public class AlertRiskFactorDocument {

    private String name;
    private int points;
    private String detail;

    protected AlertRiskFactorDocument() {
        // Construtor exigido pelo Spring Data para materializacao via reflexao.
    }

    public AlertRiskFactorDocument(String name, int points, String detail) {
        this.name = name;
        this.points = points;
        this.detail = detail;
    }

    public static AlertRiskFactorDocument fromDomain(AlertRiskFactor factor) {
        return new AlertRiskFactorDocument(factor.name(), factor.points(), factor.detail());
    }

    public AlertRiskFactor toDomain() {
        return new AlertRiskFactor(name, points, detail);
    }
}
