package com.chineselearning.dto.response;

import java.util.List;
import java.util.UUID;

import com.chineselearning.entity.QuestionType;

public record QuestionResponse(
    UUID questionId, UUID questionVersionId, int versionNo, QuestionType type, String skill,
    String text, List<Option> options, List<Option> tokens, List<Option> blanks,
    List<Option> left, List<Option> right, String target, UUID stimulusId, String passage
) {
    public QuestionResponse(UUID questionId, UUID questionVersionId, int versionNo, QuestionType type,
                            String skill, String text, List<Option> options) {
        this(questionId, questionVersionId, versionNo, type, skill, text, options,
            List.of(), List.of(), List.of(), List.of(), null, null, null);
    }

    public QuestionResponse withShuffledResponseChoices() {
        if (type != QuestionType.WORD_ORDER && type != QuestionType.MATCHING) return this;
        return new QuestionResponse(questionId, questionVersionId, versionNo, type, skill, text, options,
            shuffled(tokens), blanks, left, shuffled(right), target, stimulusId, passage);
    }

    private static List<Option> shuffled(List<Option> source) {
        var copy = new java.util.ArrayList<>(source);
        java.util.Collections.shuffle(copy);
        return List.copyOf(copy);
    }

    public record Option(String id, String text) {
    }
}
