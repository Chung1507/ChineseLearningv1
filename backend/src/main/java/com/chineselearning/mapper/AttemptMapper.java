package com.chineselearning.mapper;

import java.math.BigDecimal;

import com.chineselearning.dto.response.AttemptDetail;
import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.entity.AttemptAnswer;
import com.chineselearning.entity.AttemptQuestion;
import com.chineselearning.entity.QuestionType;
import com.chineselearning.entity.QuestionVersion;
import com.chineselearning.grading.GradingStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class AttemptMapper {
    private final ObjectMapper json;
    private final QuestionMapper questions;

    public AttemptMapper(ObjectMapper json, QuestionMapper questions) {
        this.json = json;
        this.questions = questions;
    }

    public QuestionResponse content(AttemptQuestion row, QuestionVersion version) {
        JsonNode snapshot = json.readTree(row.getContextSnapshot());
        JsonNode frozen = snapshot.has("question") ? snapshot.path("question") : snapshot;
        return frozen.has("questionVersionId")
            ? json.treeToValue(frozen, QuestionResponse.class)
            : questions.toResponse(version);
    }

    public AttemptDetail.Question question(AttemptQuestion row, QuestionVersion version, AttemptAnswer answer,
                                           boolean submitted) {
        boolean confirmed = answer != null && answer.isConfirmed();
        String status = confirmed ? "CONFIRMED" : submitted ? "UNANSWERED" : answer != null ? "DRAFT" : "UNANSWERED";
        return new AttemptDetail.Question(row.getId(), row.getPosition(), content(row, version), status,
            answer == null ? null : json.readTree(answer.getAnswerData()), answer == null ? 0 : answer.getRevision(),
            row.getMaxScore(), confirmed ? answer.getGradingStatus() : submitted ? GradingStatus.UNANSWERED : null,
            confirmed ? answer.getEarnedScore() : submitted ? BigDecimal.ZERO.setScale(4) : null,
            confirmed ? feedback(row, version, answer) : null);
    }

    public AttemptDetail.Feedback feedback(AttemptQuestion row, QuestionVersion version, AttemptAnswer answer) {
        if (!answer.isConfirmed()) {
            throw new IllegalStateException("Feedback requires a confirmed answer");
        }
        return new AttemptDetail.Feedback(answer.getGradingStatus(), answer.getEarnedScore(), row.getMaxScore(),
            correctAnswer(version), version.getExplanation());
    }

    public JsonNode correctAnswer(QuestionVersion version) {
        String field = answerField(version.getType());
        JsonNode key = questions.readObject(version.getAnswerKey(), "answer key");
        return json.createObjectNode().set(field, key.path(field));
    }

    public static String answerField(QuestionType type) {
        return type == QuestionType.SINGLE_CHOICE ? "optionId" : "text";
    }
}
