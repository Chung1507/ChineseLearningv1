package com.chineselearning.grading;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import com.chineselearning.dto.response.QuestionResponse;
import tools.jackson.databind.JsonNode;

public final class AnswerInput {
    private AnswerInput() {}

    public static boolean valid(JsonNode payload, QuestionResponse question, boolean test) {
        var value = payload.path(question.type().answerField());
        if (!payload.isObject() || payload.size() != 1) return false;
        return switch (question.type()) {
            case SINGLE_CHOICE -> value.isString() && ((test && value.asString().isEmpty())
                || ids(question.options()).contains(value.asString()));
            case MULTIPLE_CHOICE -> validIds(value, question.options());
            case WORD_ORDER -> validIds(value, question.tokens());
            case TRUE_FALSE -> value.isBoolean() || value.isNull();
            case HANZI_INPUT, PINYIN_INPUT, TRANSLATION -> text(value);
            case FILL_IN_BLANK -> value.isObject() && value.properties().stream().allMatch(entry ->
                ids(question.blanks()).contains(entry.getKey()) && text(entry.getValue()));
            case MATCHING -> value.isObject() && value.properties().stream().allMatch(entry ->
                ids(question.left()).contains(entry.getKey()) && entry.getValue().isString()
                    && ids(question.right()).contains(entry.getValue().asString()));
            case HANDWRITING -> Handwriting.valid(value);
        };
    }

    private static boolean text(JsonNode node) { return node.isString() && node.asString().length() <= 2000; }

    private static Set<String> ids(List<QuestionResponse.Option> options) {
        return options.stream().map(QuestionResponse.Option::id).collect(Collectors.toSet());
    }

    private static boolean validIds(JsonNode value, List<QuestionResponse.Option> options) {
        if (!value.isArray() || value.size() > options.size()) return false;
        var allowed = ids(options);
        var seen = new HashSet<String>();
        for (var item : value) {
            if (!item.isString() || !allowed.contains(item.asString()) || !seen.add(item.asString())) return false;
        }
        return true;
    }
}
