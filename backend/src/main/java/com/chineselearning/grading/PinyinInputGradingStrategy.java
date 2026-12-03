package com.chineselearning.grading;

import java.math.BigDecimal;

import com.chineselearning.entity.QuestionType;
import com.chineselearning.exception.InvalidQuestionDataException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class PinyinInputGradingStrategy implements GradingStrategy {
    @Override
    public QuestionType type() {
        return QuestionType.PINYIN_INPUT;
    }

    @Override
    public GradingResult grade(JsonNode prompt, JsonNode answerKey, JsonNode answer, BigDecimal maxScore) {
        var expected = PinyinNormalizer.normalize(GradingPayload.requiredText(answerKey, "text"))
            .orElseThrow(() -> new InvalidQuestionDataException("Invalid Pinyin answer key"));
        return GradingPayload.gradeText(answer, "text", maxScore,
            text -> PinyinNormalizer.normalize(text).filter(expected::equals).isPresent());
    }
}
