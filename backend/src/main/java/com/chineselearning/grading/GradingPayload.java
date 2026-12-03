package com.chineselearning.grading;

import java.math.BigDecimal;
import java.util.function.Predicate;

import com.chineselearning.exception.InvalidQuestionDataException;
import tools.jackson.databind.JsonNode;

final class GradingPayload {
    private GradingPayload() {
    }

    static String requiredText(JsonNode payload, String field) {
        JsonNode value = payload.path(field);
        if (!value.isString() || value.asString().isBlank()) {
            throw new InvalidQuestionDataException("Invalid answer key field: " + field);
        }
        return value.asString();
    }

    static GradingResult gradeText(JsonNode answer, String field, BigDecimal maxScore, Predicate<String> isCorrect) {
        if (answer == null || answer.isNull()) {
            return new GradingResult(GradingStatus.UNANSWERED, BigDecimal.ZERO, maxScore);
        }
        JsonNode value = answer.path(field);
        if (!value.isString()) {
            return new GradingResult(GradingStatus.INCORRECT, BigDecimal.ZERO, maxScore);
        }
        String text = value.asString();
        if (text.isBlank()) {
            return new GradingResult(GradingStatus.UNANSWERED, BigDecimal.ZERO, maxScore);
        }
        return isCorrect.test(text)
            ? new GradingResult(GradingStatus.CORRECT, maxScore, maxScore)
            : new GradingResult(GradingStatus.INCORRECT, BigDecimal.ZERO, maxScore);
    }
}
