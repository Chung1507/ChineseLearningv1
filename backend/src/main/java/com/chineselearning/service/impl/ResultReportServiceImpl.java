package com.chineselearning.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.chineselearning.dto.response.ResultReport;
import com.chineselearning.entity.AttemptAnswer;
import com.chineselearning.entity.AttemptQuestion;
import com.chineselearning.entity.QuestionVersion;
import com.chineselearning.grading.GradingStatus;
import com.chineselearning.mapper.ResultReportMapper;
import com.chineselearning.repository.AttemptAnswerRepository;
import com.chineselearning.repository.AttemptQuestionRepository;
import com.chineselearning.repository.QuestionVersionRepository;
import com.chineselearning.service.AttemptService;
import com.chineselearning.service.ResultReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

@Service
public class ResultReportServiceImpl implements ResultReportService {
    private final AttemptService attempts;
    private final AttemptQuestionRepository questions;
    private final AttemptAnswerRepository answers;
    private final QuestionVersionRepository versions;
    private final ResultReportMapper mapper;

    public ResultReportServiceImpl(AttemptService attempts,
                                   AttemptQuestionRepository questions, AttemptAnswerRepository answers,
                                   QuestionVersionRepository versions, ResultReportMapper mapper) {
        this.attempts = attempts;
        this.questions = questions;
        this.answers = answers;
        this.versions = versions;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public ResultReport get(String token, UUID id) {
        var attempt = attempts.owned(token, id);
        if (!attempt.hasResult()) {
            throw error(HttpStatus.CONFLICT, "RESULT_NOT_READY", "Kết quả chỉ khả dụng sau khi nộp bài.");
        }
        var rows = questions.findAllByAttemptIdOrderByPosition(id);
        var saved = answers.findAllById(rows.stream().map(AttemptQuestion::getId).toList()).stream()
            .collect(Collectors.toMap(AttemptAnswer::getAttemptQuestionId, Function.identity()));
        var pinned = versions.findAllById(rows.stream().map(AttemptQuestion::getQuestionVersionId).toList()).stream()
            .collect(Collectors.toMap(QuestionVersion::getId, Function.identity()));
        var review = rows.stream().map(row -> mapper.review(row, pinned.get(row.getQuestionVersionId()),
            saved.get(row.getId()))).toList();

        var counts = new EnumMap<GradingStatus, Long>(GradingStatus.class);
        var bySkill = new LinkedHashMap<String, Totals>();
        var byType = new LinkedHashMap<String, Totals>();
        var byLesson = new LinkedHashMap<String, Totals>();
        var byItem = new LinkedHashMap<String, Totals>();
        var recommendations = new LinkedHashMap<UUID, ResultReport.Recommendation>();
        for (var question : review) {
            counts.merge(question.gradingStatus(), 1L, Long::sum);
            String skill = question.content().skill();
            add(bySkill, skill, skill, question);
            String type = question.content().type().name();
            add(byType, type, type, question);
            question.lessons().forEach(lesson -> add(byLesson, lesson.id().toString(), lesson.title(), question));
            question.items().forEach(item -> {
                add(byItem, item.id().toString(), item.hanzi() == null ? item.meaningVi() : item.hanzi(), question);
                if (question.gradingStatus() == GradingStatus.INCORRECT || question.gradingStatus() == GradingStatus.PARTIALLY_CORRECT) {
                    recommendations.putIfAbsent(item.id(), new ResultReport.Recommendation(item,
                        "Mục kiến thức liên quan đến câu chưa đạt điểm tối đa."));
                }
            });
        }
        var levels = review.stream().flatMap(question -> question.lessons().stream())
            .map(ResultReport.Lesson::levelName).filter(java.util.Objects::nonNull).distinct().toList();
        var groups = review.stream().map(question -> question.content().skill()).distinct().toList();
        return new ResultReport(id, attempt.getMode(), attempt.getStatus(), levels, groups, review.size(), attempt.getEarnedScore(),
            attempt.getMaxScore(), percentage(attempt.getEarnedScore(), attempt.getMaxScore()),
            counts.getOrDefault(GradingStatus.CORRECT, 0L), counts.getOrDefault(GradingStatus.INCORRECT, 0L),
            counts.getOrDefault(GradingStatus.PARTIALLY_CORRECT, 0L), counts.getOrDefault(GradingStatus.UNANSWERED, 0L),
            attempt.getStartedAt(), attempt.getFinishedAt(),
            Duration.between(attempt.getStartedAt(), attempt.getFinishedAt()).getSeconds(),
            breakdown(bySkill), breakdown(byType), breakdown(byLesson), breakdown(byItem), new ArrayList<>(recommendations.values()), review);
    }

    private static void add(Map<String, Totals> totals, String id, String label, ResultReport.Review question) {
        totals.computeIfAbsent(id, ignored -> new Totals(label)).add(question);
    }

    private static List<ResultReport.Breakdown> breakdown(Map<String, Totals> totals) {
        return totals.entrySet().stream().map(entry -> {
            var total = entry.getValue();
            return new ResultReport.Breakdown(entry.getKey(), total.label, total.count, total.graded, total.earned, total.maximum,
                percentage(total.earned, total.maximum));
        }).toList();
    }

    private static BigDecimal percentage(BigDecimal earned, BigDecimal maximum) {
        return maximum.signum() == 0 ? BigDecimal.ZERO : earned.movePointRight(2).divide(maximum, 2, RoundingMode.HALF_UP);
    }

    private static ErrorResponseException error(HttpStatus status, String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return new ErrorResponseException(status, problem, null);
    }

    private static final class Totals {
        private final String label;
        private int count;
        private int graded;
        private BigDecimal earned = BigDecimal.ZERO;
        private BigDecimal maximum = BigDecimal.ZERO;

        private Totals(String label) { this.label = label; }

        private void add(ResultReport.Review question) {
            count++;
            if (question.gradingStatus() != GradingStatus.UNANSWERED) graded++;
            earned = earned.add(question.earnedScore());
            maximum = maximum.add(question.maxScore());
        }
    }
}
