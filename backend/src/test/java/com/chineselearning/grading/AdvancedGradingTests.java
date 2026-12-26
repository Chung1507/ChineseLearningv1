package com.chineselearning.grading;

import java.math.BigDecimal;
import com.chineselearning.entity.QuestionType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

class AdvancedGradingTests {
    private final ObjectMapper json = new ObjectMapper();

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        MULTIPLE_CHOICE | {"optionIds":["a","b","c"]} | {"optionIds":["a","b","d"]} | PARTIALLY_CORRECT | 0.3333
        MULTIPLE_CHOICE | {"optionIds":["a","b"]} | {"optionIds":["b","a"]} | CORRECT | 1
        MULTIPLE_CHOICE | {"optionIds":["a"]} | {"optionIds":["a","b"]} | INCORRECT | 0
        TRUE_FALSE | {"boolean":false} | {"boolean":false} | CORRECT | 1
        TRUE_FALSE | {"boolean":false} | {"boolean":null} | UNANSWERED | 0
        FILL_IN_BLANK | {"map":{"a":"Một","b":"hai"}} | {"map":{"a":"  MỘT。 ","b":"ba"}} | PARTIALLY_CORRECT | 0.5
        MATCHING | {"map":{"a":"x","b":"y"}} | {"map":{"a":"x"}} | PARTIALLY_CORRECT | 0.5
        WORD_ORDER | {"tokenIds":["x","y"]} | {"tokenIds":["y","x"]} | INCORRECT | 0
        TRANSLATION | {"text":"Tôi là học sinh"} | {"text":"  TÔI  là học sinh. "} | CORRECT | 1
        TRANSLATION | {"text":"Tôi là học sinh"} | {"text":"Toi la hoc sinh"} | INCORRECT | 0
        HANDWRITING | {"strokes":[[[0.2,0.5],[0.8,0.5]]]} | {"strokes":[[[0.21,0.51],[0.4,0.49],[0.78,0.52]]]} | CORRECT | 1
        HANDWRITING | {"strokes":[[[0.2,0.5],[0.8,0.5]]]} | {"strokes":[[[0.8,0.5],[0.2,0.5]]]} | INCORRECT | 0
        HANDWRITING | {"strokes":[[[0.2,0.5],[0.8,0.5]]]} | {"strokes":[[[0.2,0.5],[1.2,0.5]]]} | INCORRECT | 0
        """)
    void gradesAdvancedAnswers(QuestionType type, String key, String answer, GradingStatus status, String score) {
        var result = AdvancedGrading.grade(type, json.readTree(key), json.readTree(answer), BigDecimal.ONE);
        assertThat(result.status()).isEqualTo(status);
        assertThat(result.earnedScore()).isEqualByComparingTo(score);
    }
}
