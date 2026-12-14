package com.coopshield.soc.risk.infrastructure.mongo;

import com.coopshield.soc.risk.domain.RiskFactor;

public class RiskFactorDocument {

    private String name;
    private int points;
    private String detail;

    protected RiskFactorDocument() {
        // Construtor exigido pelo Spring Data para materializacao via reflexao.
    }

    public RiskFactorDocument(String name, int points, String detail) {
        this.name = name;
        this.points = points;
        this.detail = detail;
    }

    public static RiskFactorDocument fromDomain(RiskFactor factor) {
        return new RiskFactorDocument(factor.name(), factor.points(), factor.detail());
    }

    public RiskFactor toDomain() {
        return new RiskFactor(name, points, detail);
    }
}
