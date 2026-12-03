package com.chineselearning.grading;

import java.math.BigDecimal;

import com.chineselearning.entity.QuestionType;
import tools.jackson.databind.JsonNode;

public interface GradingStrategy {
    QuestionType type();
    GradingResult grade(JsonNode prompt, JsonNode answerKey, JsonNode answer, BigDecimal maxScore);
}
