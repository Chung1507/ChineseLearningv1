package com.chineselearning.grading;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.chineselearning.dto.request.GradingRequest;
import com.chineselearning.entity.QuestionType;
import com.chineselearning.entity.QuestionVersion;
import com.chineselearning.exception.InvalidQuestionDataException;
import com.chineselearning.mapper.QuestionMapper;
import com.chineselearning.repository.QuestionVersionRepository;
import com.chineselearning.service.impl.GradingServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static com.chineselearning.grading.GradingStatus.CORRECT;
import static com.chineselearning.grading.GradingStatus.INCORRECT;
import static com.chineselearning.grading.GradingStatus.UNANSWERED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GradingEngineTests {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final BigDecimal MAX = new BigDecimal("0.7500");
    private static final String CHOICE_PROMPT = """
        {"text":"Pick an option","options":[{"id":"a","text":"First"},{"id":"b","text":"Second"}]}
        """;

    @ParameterizedTest
    @CsvSource({"a,CORRECT", "b,INCORRECT", "unknown,INCORRECT", "' a ',INCORRECT", "' ',UNANSWERED"})
    void singleChoiceMatchesTheOptionId(String option, GradingStatus status) {
        var result = new SingleChoiceGradingStrategy().grade(JSON.readTree(CHOICE_PROMPT),
            answer("optionId", "a"), answer("optionId", option), MAX);
        assertResult(result, status);
    }

    @ParameterizedTest
    @CsvSource({"学生,CORRECT", "'  学生  ',CORRECT", "學生,INCORRECT", "'学 生',INCORRECT", "' ',UNANSWERED"})
    void hanziTrimsEdgesButPreservesSpelling(String input, GradingStatus status) {
        var result = new HanziInputGradingStrategy().grade(JSON.createObjectNode(),
            answer("text", "学生"), answer("text", input), MAX);
        assertResult(result, status);
    }

    @Test
    void hanziUsesCanonicalUnicodeEquivalence() {
        var result = new HanziInputGradingStrategy().grade(JSON.createObjectNode(),
            answer("text", "学é"), answer("text", "学e\u0301"), MAX);
        assertResult(result, CORRECT);
    }

    @ParameterizedTest
    @CsvSource(value = {
        "xuéshēng | XUE2SHENG1 | CORRECT",
        "xuéshēng | xue2 sheng1 | CORRECT",
        "xuéshēng | xue3sheng1 | INCORRECT",
        "xuéshēng | xuesheng | INCORRECT",
        "lǜ | LÜ4 | CORRECT",
        "lǜ | lv4 | CORRECT",
        "lǜ | lu:4 | CORRECT",
        "lǜ | lu4 | INCORRECT",
        "xué | xve2 | CORRECT",
        "péngyou | peng2you5 | CORRECT",
        "péngyou | peng2you0 | CORRECT",
        "péngyou | peng2 you | CORRECT",
        "péngyou | peng2you3 | INCORRECT",
        "kāfēi | ka1fei1 | CORRECT",
        "niúnǎi | niu2nai3 | CORRECT",
        "lǎoshī | lao3shi1 | CORRECT",
        "yīshēng | yi1sheng1 | CORRECT",
        "shuǐ | shui3 | CORRECT",
        "chá | cha2 | CORRECT",
        "xī’ān | xi1an1 | CORRECT",
        "xiān | xi1an1 | INCORRECT",
        "fāng’àn | fang1 an4 | CORRECT",
        "nǐhǎo | ni2hao3 | INCORRECT",
        "nǐhǎo | ' ' | UNANSWERED",
    }, delimiter = '|')
    void pinyinComparesSyllablesAndTones(String expected, String input, GradingStatus status) {
        var result = new PinyinInputGradingStrategy().grade(JSON.createObjectNode(),
            answer("text", expected), answer("text", input), MAX);
        assertResult(result, status);
    }

    @ParameterizedTest
    @ValueSource(strings = {"nǐ3", "mǎ6", "6ma", "zhh1", "bǒokk", "xūe2", "hǎǒ", "nǐ''hǎo", "ma3!", "ma33"})
    void rejectsMalformedPinyin(String input) {
        assertThat(PinyinNormalizer.normalize(input)).isEmpty();
        var result = new PinyinInputGradingStrategy().grade(JSON.createObjectNode(),
            answer("text", "nǐhǎo"), answer("text", input), MAX);
        assertResult(result, INCORRECT);
    }

    @Test
    void distinguishesUnansweredWrongShapeAndBrokenQuestion() {
        var strategy = new SingleChoiceGradingStrategy();
        var prompt = JSON.readTree(CHOICE_PROMPT);
        var key = answer("optionId", "b");
        assertResult(strategy.grade(prompt, key, null, MAX), UNANSWERED);
        assertResult(strategy.grade(prompt, key, JSON.readTree("null"), MAX), UNANSWERED);
        assertResult(strategy.grade(prompt, key, JSON.readTree("{\"optionId\":2}"), MAX), INCORRECT);
        assertResult(strategy.grade(prompt, key, JSON.readTree("\"b\""), MAX), INCORRECT);
        assertThatThrownBy(() -> strategy.grade(prompt, answer("optionId", "missing"), null, MAX))
            .isInstanceOf(InvalidQuestionDataException.class);
        assertThatThrownBy(() -> new PinyinInputGradingStrategy().grade(prompt, answer("text", "ma6"), null, MAX))
            .isInstanceOf(InvalidQuestionDataException.class);
    }

    @Test
    void gradesThePinnedVersionWithTheServerMaximum() {
        var id = UUID.randomUUID();
        var repository = mock(QuestionVersionRepository.class);
        var version = mock(QuestionVersion.class);
        when(repository.findById(id)).thenReturn(Optional.of(version));
        when(version.getSchemaVersion()).thenReturn(1);
        when(version.getType()).thenReturn(QuestionType.SINGLE_CHOICE);
        when(version.getPrompt()).thenReturn(CHOICE_PROMPT);
        when(version.getAnswerKey()).thenReturn("{\"optionId\":\"b\"}");

        var grading = new GradingServiceImpl(repository, new QuestionMapper(JSON),
            List.of(new SingleChoiceGradingStrategy(), new HanziInputGradingStrategy()));
        var submitted = JSON.createObjectNode().put("optionId", "b").put("maxScore", 999).put("earnedScore", 999);
        assertResult(grading.grade(new GradingRequest(id, submitted, MAX)), CORRECT);
        assertThatThrownBy(() -> grading.grade(new GradingRequest(UUID.randomUUID(), submitted, MAX)))
            .isInstanceOf(InvalidQuestionDataException.class);
    }

    private static JsonNode answer(String field, String value) {
        return JSON.createObjectNode().put(field, value);
    }

    private static void assertResult(GradingResult result, GradingStatus status) {
        assertThat(result.status()).isEqualTo(status);
        assertThat(result.maxScore()).isEqualByComparingTo(MAX);
        assertThat(result.earnedScore()).isEqualByComparingTo(status == CORRECT ? MAX : BigDecimal.ZERO);
    }
}
