package com.chineselearning.dto.response;

import java.util.List;
import java.util.UUID;

import com.chineselearning.entity.QuestionType;

public record QuestionResponse(
    UUID questionId, UUID questionVersionId, int versionNo, QuestionType type, String skill,
    String text, List<Option> options
) {
    public record Option(String id, String text) {
    }
}
