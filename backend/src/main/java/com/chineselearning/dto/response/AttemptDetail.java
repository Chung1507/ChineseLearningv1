package com.chineselearning.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.chineselearning.grading.GradingStatus;
import tools.jackson.databind.JsonNode;

public record AttemptDetail(UUID attemptId, String status, int currentPosition, List<String> levelNames, List<Question> questions,
                            Summary summary, String mode, Instant expiresAt, Instant serverTime) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Question(UUID questionId, int position, QuestionResponse content, String status,
                           JsonNode answer, int revision, boolean flagged, BigDecimal maxScore, GradingStatus gradingStatus,
                           BigDecimal earnedScore, Feedback feedback) {
    }

    public record Feedback(GradingStatus gradingStatus, BigDecimal earnedScore, BigDecimal maxScore,
                           JsonNode correctAnswer, String explanation) {
    }

    public record Summary(UUID attemptId, String status, Instant finishedAt, BigDecimal earnedScore,
                          BigDecimal maxScore, BigDecimal scorePercentage, long correct, long incorrect,
                          long partiallyCorrect, long unanswered) {
    }

    public record ListItem(UUID attemptId, String mode, String status, Instant startedAt,
                           Instant expiresAt, Instant finishedAt, BigDecimal earnedScore, BigDecimal maxScore) {
    }

    public record History(List<ListItem> items, boolean hasNext) {
    }

    public record Progress(int currentPosition) {
    }
}
