package com.coopshield.soc.risk.infrastructure.web;

import com.coopshield.soc.risk.domain.RiskFactor;

public record RiskFactorResponse(String name, int points, String detail) {

    public static RiskFactorResponse from(RiskFactor factor) {
        return new RiskFactorResponse(factor.name(), factor.points(), factor.detail());
    }
}
