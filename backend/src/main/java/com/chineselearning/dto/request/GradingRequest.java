package com.chineselearning.dto.request;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

/** Internal command. The version and max score come from server-owned data. */
public record GradingRequest(UUID questionVersionId, JsonNode answer, BigDecimal maxScore) {
    public GradingRequest {
        Objects.requireNonNull(questionVersionId, "Question version is required");
        Objects.requireNonNull(maxScore, "Maximum score is required");
        if (maxScore.signum() <= 0) {
            throw new IllegalArgumentException("Maximum score must be positive");
        }
    }
}
