package com.chineselearning.grading;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import com.chineselearning.entity.QuestionType;
import com.chineselearning.exception.InvalidQuestionDataException;
import tools.jackson.databind.JsonNode;

public final class AdvancedGrading {
    public static final List<QuestionType> TYPES = List.of(QuestionType.MULTIPLE_CHOICE, QuestionType.TRUE_FALSE,
        QuestionType.FILL_IN_BLANK, QuestionType.MATCHING, QuestionType.WORD_ORDER, QuestionType.HANDWRITING,
        QuestionType.TRANSLATION);

    private AdvancedGrading() {}

    public static GradingResult grade(QuestionType type, JsonNode key, JsonNode answer, BigDecimal max) {
        var expected = key.path(type.answerField());
        var actual = answer == null ? null : answer.path(type.answerField());
        if (type == QuestionType.TRANSLATION) {
            String target = normalized(GradingPayload.requiredText(key, "text"));
            return GradingPayload.gradeText(answer, "text", max, text -> target.equals(normalized(text)));
        }
        requireKey(type, expected);
        if (empty(actual)) return new GradingResult(GradingStatus.UNANSWERED, BigDecimal.ZERO, max);
        return switch (type) {
            case MULTIPLE_CHOICE -> {
                var targets = strings(expected);
                var selected = strings(actual);
                int correct = (int) selected.stream().filter(targets::contains).count();
                yield score(Math.max(0, 2 * correct - selected.size()), targets.size(), max);
            }
            case TRUE_FALSE, WORD_ORDER -> score(expected.equals(actual) ? 1 : 0, 1, max);
            case FILL_IN_BLANK, MATCHING -> {
                int correct = 0;
                for (String id : expected.propertyNames()) {
                    var value = actual.path(id);
                    if (value.isString() && (type == QuestionType.MATCHING
                        ? expected.path(id).asString().equals(value.asString())
                        : normalized(expected.path(id).asString()).equals(normalized(value.asString())))) correct++;
                }
                yield score(correct, expected.size(), max);
            }
            case HANDWRITING -> score(Handwriting.matches(expected, actual) ? 1 : 0, 1, max);
            default -> throw new IllegalArgumentException("Unsupported advanced question type");
        };
    }

    public static boolean empty(JsonNode value) {
        if (value == null || value.isMissingNode() || value.isNull()) return true;
        if (value.isString()) return value.asString().isBlank();
        if (value.isArray()) return value.isEmpty();
        if (value.isObject()) {
            for (var entry : value.properties()) {
                if (!empty(entry.getValue())) return false;
            }
            return true;
        }
        return false;
    }

    private static void requireKey(QuestionType type, JsonNode expected) {
        boolean valid = switch (type) {
            case TRUE_FALSE -> expected.isBoolean();
            case MULTIPLE_CHOICE, WORD_ORDER -> expected.isArray() && !expected.isEmpty()
                && strings(expected).size() == expected.size();
            case FILL_IN_BLANK, MATCHING -> expected.isObject() && !expected.isEmpty()
                && expected.properties().stream().allMatch(entry -> entry.getValue().isString()
                    && !entry.getValue().asString().isBlank());
            case HANDWRITING -> Handwriting.valid(expected) && !expected.isEmpty();
            default -> false;
        };
        if (!valid) throw new InvalidQuestionDataException("Invalid answer key for " + type);
    }

    private static HashSet<String> strings(JsonNode values) {
        var output = new HashSet<String>();
        for (var value : values) if (value.isString() && !value.asString().isBlank()) output.add(value.asString());
        return output;
    }

    private static String normalized(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).strip().replaceAll("(?U)\\s+", " ")
            .replaceFirst("[.!?。！？]+$", "").strip().toLowerCase(Locale.ROOT);
    }

    private static GradingResult score(int correct, int total, BigDecimal max) {
        var status = correct == total ? GradingStatus.CORRECT : correct == 0 ? GradingStatus.INCORRECT
            : GradingStatus.PARTIALLY_CORRECT;
        return new GradingResult(status, max.multiply(BigDecimal.valueOf(correct))
            .divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP), max);
    }
}
