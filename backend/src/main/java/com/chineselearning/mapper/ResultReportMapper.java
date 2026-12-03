package com.chineselearning.mapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.chineselearning.dto.response.ResultReport;
import com.chineselearning.entity.AttemptAnswer;
import com.chineselearning.entity.AttemptQuestion;
import com.chineselearning.entity.QuestionVersion;
import com.chineselearning.grading.GradingStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class ResultReportMapper {
    private final AttemptMapper attempts;
    private final ObjectMapper json;

    public ResultReportMapper(AttemptMapper attempts, ObjectMapper json) {
        this.attempts = attempts;
        this.json = json;
    }

    public ResultReport.Review review(AttemptQuestion row, QuestionVersion version, AttemptAnswer answer) {
        var labels = json.readTree(row.getContextSnapshot()).path("labels");
        boolean confirmed = answer != null && answer.isConfirmed();
        return new ResultReport.Review(row.getId(), row.getPosition(), attempts.content(row, version),
            answer == null ? null : json.readTree(answer.getAnswerData()), attempts.correctAnswer(version), confirmed,
            confirmed ? answer.getGradingStatus() : GradingStatus.UNANSWERED,
            confirmed ? answer.getEarnedScore() : BigDecimal.ZERO, row.getMaxScore(), version.getExplanation(),
            labels(labels.path("lessons"), ResultReport.Lesson.class), labels(labels.path("items"), ResultReport.Item.class));
    }

    private <T> List<T> labels(JsonNode array, Class<T> type) {
        var result = new ArrayList<T>();
        if (array.isArray()) {
            for (JsonNode entry : array) result.add(json.treeToValue(entry, type));
        }
        return result.stream().distinct().toList();
    }
}
