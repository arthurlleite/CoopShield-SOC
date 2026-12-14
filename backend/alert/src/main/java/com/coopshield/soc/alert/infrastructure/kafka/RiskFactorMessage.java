package com.coopshield.soc.alert.infrastructure.kafka;

public record RiskFactorMessage(String name, int points, String detail) {
}
