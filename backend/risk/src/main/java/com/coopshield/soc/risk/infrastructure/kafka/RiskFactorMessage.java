package com.coopshield.soc.risk.infrastructure.kafka;

import com.coopshield.soc.risk.domain.RiskFactor;

public record RiskFactorMessage(String name, int points, String detail) {

    public static RiskFactorMessage from(RiskFactor factor) {
        return new RiskFactorMessage(factor.name(), factor.points(), factor.detail());
    }
}
