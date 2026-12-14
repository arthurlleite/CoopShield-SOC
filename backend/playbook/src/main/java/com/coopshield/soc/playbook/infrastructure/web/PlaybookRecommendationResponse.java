package com.coopshield.soc.playbook.infrastructure.web;

import com.coopshield.soc.playbook.domain.PlaybookRecommendation;

import java.util.List;

public record PlaybookRecommendationResponse(
        int rank, List<String> matchedRuleIds, int hintCount, String rationale, PlaybookResponse playbook
) {

    public static PlaybookRecommendationResponse from(int rank, PlaybookRecommendation recommendation) {
        return new PlaybookRecommendationResponse(rank, recommendation.matchedRuleIds(), recommendation.hintCount(),
                recommendation.rationale(), PlaybookResponse.from(recommendation.playbook()));
    }
}
