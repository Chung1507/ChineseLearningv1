package com.chineselearning.grading;

import java.math.BigDecimal;
import java.text.Normalizer;

import com.chineselearning.entity.QuestionType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class HanziInputGradingStrategy implements GradingStrategy {
    @Override
    public QuestionType type() {
        return QuestionType.HANZI_INPUT;
    }

    @Override
    public GradingResult grade(JsonNode prompt, JsonNode answerKey, JsonNode answer, BigDecimal maxScore) {
        String expected = normalize(GradingPayload.requiredText(answerKey, "text"));
        return GradingPayload.gradeText(answer, "text", maxScore, text -> expected.equals(normalize(text)));
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text.strip(), Normalizer.Form.NFC);
    }
}
