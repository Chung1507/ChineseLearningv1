package com.chineselearning.grading;

import java.math.BigDecimal;
import java.util.Objects;

public record GradingResult(GradingStatus status, BigDecimal earnedScore, BigDecimal maxScore) {
    public GradingResult {
        Objects.requireNonNull(status);
        Objects.requireNonNull(earnedScore);
        Objects.requireNonNull(maxScore);
        if (maxScore.signum() <= 0 || earnedScore.signum() < 0 || earnedScore.compareTo(maxScore) > 0) {
            throw new IllegalArgumentException("Earned score must be between zero and the maximum");
        }
    }
}
