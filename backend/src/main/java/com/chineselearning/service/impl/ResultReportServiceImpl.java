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
import com.chineselearning.repository.AttemptRepository;
import com.chineselearning.repository.QuestionVersionRepository;
import com.chineselearning.service.GuestSessionService;
import com.chineselearning.service.ResultReportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

@Service
public class ResultReportServiceImpl implements ResultReportService {
    private final GuestSessionService guests;
    private final AttemptRepository attempts;
    private final AttemptQuestionRepository questions;
    private final AttemptAnswerRepository answers;
    private final QuestionVersionRepository versions;
    private final ResultReportMapper mapper;

    public ResultReportServiceImpl(GuestSessionService guests, AttemptRepository attempts,
                                   AttemptQuestionRepository questions, AttemptAnswerRepository answers,
                                   QuestionVersionRepository versions, ResultReportMapper mapper) {
        this.guests = guests;
        this.attempts = attempts;
        this.questions = questions;
        this.answers = answers;
        this.versions = versions;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public ResultReport get(String token, UUID id) {
        var guest = guests.resolveCurrentGuestId(token).orElseThrow(() ->
            error(HttpStatus.UNAUTHORIZED, "GUEST_SESSION_REQUIRED", "Hãy khởi tạo phiên khách."));
        var attempt = attempts.findByIdAndGuestSessionId(id, guest).orElseThrow(() ->
            error(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND", "Không tìm thấy bài luyện."));
        if (!"SUBMITTED".equals(attempt.getStatus())) {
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
        var byType = new LinkedHashMap<String, Totals>();
        var byLesson = new LinkedHashMap<String, Totals>();
        var byItem = new LinkedHashMap<String, Totals>();
        var recommendations = new LinkedHashMap<UUID, ResultReport.Recommendation>();
        for (var question : review) {
            counts.merge(question.gradingStatus(), 1L, Long::sum);
            String type = question.content().type().name();
            add(byType, type, type, question);
            question.lessons().forEach(lesson -> add(byLesson, lesson.id().toString(), lesson.title(), question));
            question.items().forEach(item -> {
                add(byItem, item.id().toString(), item.hanzi() == null ? item.meaningVi() : item.hanzi(), question);
                if (question.gradingStatus() == GradingStatus.INCORRECT) {
                    recommendations.putIfAbsent(item.id(), new ResultReport.Recommendation(item,
                        "Từ vựng liên quan đến câu trả lời sai trong bài này."));
                }
            });
        }
        var levels = review.stream().flatMap(question -> question.lessons().stream())
            .map(ResultReport.Lesson::levelName).filter(java.util.Objects::nonNull).distinct().toList();
        var groups = review.stream().map(question -> question.content().skill()).distinct().toList();
        return new ResultReport(id, attempt.getMode(), levels, groups, review.size(), attempt.getEarnedScore(),
            attempt.getMaxScore(), percentage(attempt.getEarnedScore(), attempt.getMaxScore()),
            counts.getOrDefault(GradingStatus.CORRECT, 0L), counts.getOrDefault(GradingStatus.INCORRECT, 0L),
            counts.getOrDefault(GradingStatus.PARTIALLY_CORRECT, 0L), counts.getOrDefault(GradingStatus.UNANSWERED, 0L),
            attempt.getStartedAt(), attempt.getFinishedAt(),
            Duration.between(attempt.getStartedAt(), attempt.getFinishedAt()).getSeconds(),
            breakdown(byType), breakdown(byLesson), breakdown(byItem), new ArrayList<>(recommendations.values()), review);
    }

    private static void add(Map<String, Totals> totals, String id, String label, ResultReport.Review question) {
        totals.computeIfAbsent(id, ignored -> new Totals(label)).add(question);
    }

    private static List<ResultReport.Breakdown> breakdown(Map<String, Totals> totals) {
        return totals.entrySet().stream().map(entry -> {
            var total = entry.getValue();
            return new ResultReport.Breakdown(entry.getKey(), total.label, total.count, total.earned, total.maximum,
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
        private BigDecimal earned = BigDecimal.ZERO;
        private BigDecimal maximum = BigDecimal.ZERO;

        private Totals(String label) { this.label = label; }

        private void add(ResultReport.Review question) {
            count++;
            earned = earned.add(question.earnedScore());
            maximum = maximum.add(question.maxScore());
        }
    }
}
