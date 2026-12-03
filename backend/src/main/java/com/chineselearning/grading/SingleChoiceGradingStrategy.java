package com.chineselearning.grading;

import java.math.BigDecimal;

import com.chineselearning.entity.QuestionType;
import com.chineselearning.exception.InvalidQuestionDataException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class SingleChoiceGradingStrategy implements GradingStrategy {
    @Override
    public QuestionType type() {
        return QuestionType.SINGLE_CHOICE;
    }

    @Override
    public GradingResult grade(JsonNode prompt, JsonNode answerKey, JsonNode answer, BigDecimal maxScore) {
        String expected = GradingPayload.requiredText(answerKey, "optionId");
        JsonNode options = prompt.path("options");
        int matches = 0;
        if (options.isArray()) {
            for (JsonNode option : options) {
                JsonNode id = option.path("id");
                if (id.isString() && expected.equals(id.asString())) {
                    matches++;
                }
            }
        }
        if (matches != 1 || options.size() < 2) {
            throw new InvalidQuestionDataException("Single choice answer key must identify one of the options");
        }
        return GradingPayload.gradeText(answer, "optionId", maxScore, expected::equals);
    }
}
