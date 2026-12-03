package com.chineselearning.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.chineselearning.dto.request.AttemptUpdate;
import com.chineselearning.dto.request.GradingRequest;
import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.request.RetryAttempt;
import com.chineselearning.dto.response.AttemptDetail;
import com.chineselearning.dto.response.AttemptResponse;
import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.entity.Attempt;
import com.chineselearning.entity.AttemptAnswer;
import com.chineselearning.entity.AttemptQuestion;
import com.chineselearning.entity.QuestionType;
import com.chineselearning.entity.QuestionVersion;
import com.chineselearning.grading.GradingStatus;
import com.chineselearning.mapper.AttemptMapper;
import com.chineselearning.repository.AttemptAnswerRepository;
import com.chineselearning.repository.AttemptQuestionRepository;
import com.chineselearning.repository.AttemptRepository;
import com.chineselearning.repository.QuestionVersionRepository;
import com.chineselearning.repository.QuestionVersionRepository.ContextLabels;
import com.chineselearning.service.AttemptService;
import com.chineselearning.service.GradingService;
import com.chineselearning.service.GuestSessionService;
import com.chineselearning.service.QuestionBankService;
import com.chineselearning.service.TestGenerationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Service
public class AttemptServiceImpl implements AttemptService {
    private final GuestSessionService guests;
    private final TestGenerationService generation;
    private final AttemptRepository attempts;
    private final AttemptQuestionRepository questions;
    private final QuestionVersionRepository versions;
    private final ObjectMapper json;
    private final AttemptAnswerRepository answers;
    private final GradingService grading;
    private final AttemptMapper mapper;
    private final QuestionBankService bank;

    public AttemptServiceImpl(GuestSessionService guests, TestGenerationService generation,
                              AttemptRepository attempts, AttemptQuestionRepository questions,
                              QuestionVersionRepository versions, ObjectMapper json, AttemptAnswerRepository answers,
                              GradingService grading, AttemptMapper mapper, QuestionBankService bank) {
        this.guests = guests;
        this.generation = generation;
        this.attempts = attempts;
        this.questions = questions;
        this.versions = versions;
        this.json = json;
        this.answers = answers;
        this.grading = grading;
        this.mapper = mapper;
        this.bank = bank;
    }

    @Override
    @Transactional
    public AttemptResponse create(String guestToken, PracticeConfiguration config) {
        var owner = owner(guestToken);
        ensureNoActive(owner);
        return persist(owner, config.mode(), json.writeValueAsString(config), generation.generate(config));
    }

    @Override
    @Transactional
    public AttemptResponse retry(String token, UUID id, RetryAttempt input) {
        UUID guest = owner(token);
        Attempt original = attempts.findByIdAndGuestSessionId(id, guest).orElseThrow(() ->
            error(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND", "Không tìm thấy bài luyện."));
        if (!"SUBMITTED".equals(original.getStatus())) {
            throw error(HttpStatus.CONFLICT, "RESULT_NOT_READY", "Hãy nộp bài trước khi luyện lại.");
        }
        ensureNoActive(guest);
        var rows = questions.findAllByAttemptIdOrderByPosition(id);
        var saved = answersFor(rows);
        var pinned = versions.findAllById(rows.stream().map(AttemptQuestion::getQuestionVersionId).toList()).stream()
            .collect(Collectors.toMap(QuestionVersion::getId, QuestionVersion::getQuestionId));
        var requested = new LinkedHashSet<UUID>();
        for (var row : rows) {
            var answer = saved.get(row.getId());
            if (input.mode() == RetryAttempt.Mode.ALL_QUESTIONS
                || (answer != null && answer.isConfirmed() && answer.getGradingStatus() == GradingStatus.INCORRECT)) {
                requested.add(pinned.get(row.getQuestionVersionId()));
            }
        }
        if (requested.isEmpty()) {
            throw error(HttpStatus.UNPROCESSABLE_CONTENT, "NO_RETRY_QUESTIONS", "Không có câu phù hợp để luyện lại.");
        }
        var config = config(original);
        var scope = config.has("scope") ? json.treeToValue(config.path("scope"), PracticeConfiguration.Scope.class)
            : new PracticeConfiguration.Scope(null, null, null);
        var published = bank.findPublishedRetry(scope.levelIds(), scope.lessonIds(), scope.itemIds(), requested)
            .stream().collect(Collectors.toMap(QuestionResponse::questionId, Function.identity()));
        var unavailable = requested.stream().filter(question -> !published.containsKey(question)).toList();
        if (published.isEmpty()) {
            var problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
                "Các câu đã chọn không còn khả dụng.");
            problem.setProperty("code", "NO_RETRY_QUESTIONS");
            problem.setProperty("availableCount", 0);
            problem.setProperty("unavailableQuestionIds", unavailable);
            throw new ErrorResponseException(HttpStatus.UNPROCESSABLE_CONTENT, problem, null);
        }
        if (!input.acceptedUnavailableIds().equals(new java.util.HashSet<>(unavailable))) {
            var body = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Phạm vi hiện tại đã thay đổi. Hãy xác nhận số câu còn khả dụng.");
            body.setProperty("code", "RETRY_SCOPE_CHANGED");
            body.setProperty("availableCount", published.size());
            body.setProperty("unavailableQuestionIds", unavailable);
            throw new ErrorResponseException(HttpStatus.CONFLICT, body, null);
        }
        var selected = requested.stream().filter(published::containsKey).map(published::get).toList();
        config.remove("currentPosition");
        config.put("questionCount", selected.size());
        config.put("retrySourceAttemptId", id.toString());
        config.put("retryMode", input.mode().name());
        return persist(guest, original.getMode(), json.writeValueAsString(config), selected);
    }

    private void ensureNoActive(UUID owner) {
        attempts.findByGuestSessionIdAndStatus(owner, "IN_PROGRESS").ifPresent(attempt -> {
            var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Bạn đã có một bài luyện đang làm.");
            problem.setProperty("code", "ACTIVE_ATTEMPT_EXISTS");
            problem.setProperty("attemptId", attempt.getId());
            throw new ErrorResponseException(HttpStatus.CONFLICT, problem, null);
        });
    }

    private AttemptResponse persist(UUID owner, String mode, String config, List<QuestionResponse> selected) {
        var versionIds = selected.stream().map(QuestionResponse::questionVersionId).toArray(UUID[]::new);
        var labels = versions.findContextLabels(versionIds).stream()
            .collect(Collectors.toMap(ContextLabels::getVersionId, ContextLabels::getLabels));
        var attempt = attempts.save(new Attempt(owner, mode, config,
            selected.size(), Instant.now()));
        var rows = new ArrayList<AttemptQuestion>(selected.size());
        for (int index = 0; index < selected.size(); index++) {
            var question = selected.get(index);
            var context = Map.of("question", question, "labels", json.readTree(labels.get(question.questionVersionId())));
            rows.add(new AttemptQuestion(attempt.getId(), question.questionVersionId(), index + 1,
                json.writeValueAsString(context)));
        }
        questions.saveAll(rows);
        return new AttemptResponse(attempt.getId(), attempt.getStatus(), selected.size());
    }

    @Override
    @Transactional
    public AttemptResponse.Availability preview(String token, PracticeConfiguration config) {
        owner(token);
        return generation.preview(config);
    }

    @Override
    @Transactional
    public Optional<AttemptDetail> active(String token) {
        return attempts.findByGuestSessionIdAndStatus(owner(token), "IN_PROGRESS").map(this::detail);
    }

    @Override
    @Transactional
    public AttemptDetail get(String token, UUID id) {
        Attempt attempt = owned(token, id);
        requireNotCancelled(attempt);
        return detail(attempt);
    }

    @Override
    @Transactional
    public AttemptDetail.Question question(String token, UUID id, UUID questionId) {
        Attempt attempt = owned(token, id);
        requireNotCancelled(attempt);
        var row = questionRow(id, questionId);
        return mapper.question(row, version(row), answers.findById(questionId).orElse(null),
            "SUBMITTED".equals(attempt.getStatus()));
    }

    @Override
    @Transactional
    public AttemptDetail.Question saveAnswer(String token, UUID id, UUID questionId, AttemptUpdate.Answer input) {
        Attempt attempt = owned(token, id);
        requireInProgress(attempt);
        var row = questionRow(id, questionId);
        var version = version(row);
        var answer = answers.findById(questionId).orElseGet(() -> new AttemptAnswer(questionId));
        if (answer.isConfirmed()) {
            throw error(HttpStatus.CONFLICT, "ANSWER_CONFIRMED", "Câu trả lời đã được xác nhận.");
        }
        JsonNode payload = input.answer();
        validateAnswer(payload, mapper.content(row, version));
        if (answer.getAnswerData() != null && json.readTree(answer.getAnswerData()).equals(payload)) {
            return mapper.question(row, version, answer, false);
        }
        if (answer.getRevision() != input.revision()) {
            throw error(HttpStatus.CONFLICT, "STALE_ANSWER", "Đáp án đã thay đổi. Hãy tải lại câu hỏi.");
        }
        Instant now = Instant.now();
        answer.save(json.writeValueAsString(payload), now);
        answer = answers.save(answer);
        attempt.touch(now);
        return mapper.question(row, version, answer, false);
    }

    @Override
    @Transactional
    public AttemptDetail.Feedback confirm(String token, UUID id, UUID questionId) {
        Attempt attempt = owned(token, id);
        requireNotCancelled(attempt);
        var row = questionRow(id, questionId);
        var version = version(row);
        var answer = answers.findById(questionId).orElse(null);
        if (answer != null && answer.isConfirmed()) {
            return mapper.feedback(row, version, answer);
        }
        requireInProgress(attempt);
        if (answer == null) {
            throw error(HttpStatus.CONFLICT, "ANSWER_NOT_SAVED", "Hãy lưu đáp án trước khi xác nhận.");
        }
        var result = grading.grade(new GradingRequest(row.getQuestionVersionId(),
            json.readTree(answer.getAnswerData()), row.getMaxScore()));
        Instant now = Instant.now();
        answer.confirm(result, now);
        attempt.touch(now);
        return mapper.feedback(row, version, answer);
    }

    @Override
    @Transactional
    public AttemptDetail.Progress saveProgress(String token, UUID id, int position) {
        Attempt attempt = owned(token, id);
        requireInProgress(attempt);
        if (!questions.existsByAttemptIdAndPosition(id, position)) {
            throw error(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_POSITION", "Vị trí không thuộc bài luyện.");
        }
        ObjectNode config = config(attempt);
        config.put("currentPosition", position);
        attempt.saveProgress(json.writeValueAsString(config), Instant.now());
        return new AttemptDetail.Progress(position);
    }

    @Override
    @Transactional
    public AttemptDetail.Summary submit(String token, UUID id) {
        Attempt attempt = owned(token, id);
        if (!"SUBMITTED".equals(attempt.getStatus())) {
            requireInProgress(attempt);
        }
        var rows = questions.findAllByAttemptIdOrderByPosition(id);
        var saved = answersFor(rows);
        if ("IN_PROGRESS".equals(attempt.getStatus())) {
            var earned = saved.values().stream().filter(AttemptAnswer::isConfirmed)
                .map(AttemptAnswer::getEarnedScore).reduce(BigDecimal.ZERO, BigDecimal::add);
            var maximum = rows.stream().map(AttemptQuestion::getMaxScore).reduce(BigDecimal.ZERO, BigDecimal::add);
            attempt.submit(earned.setScale(4), maximum, Instant.now().truncatedTo(ChronoUnit.MICROS));
        }
        return summary(attempt, rows.size(), saved);
    }

    @Override
    @Transactional
    public void cancel(String token, UUID id) {
        Attempt attempt = owned(token, id);
        requireInProgress(attempt);
        attempt.cancel(Instant.now());
    }

    private AttemptDetail detail(Attempt attempt) {
        var rows = questions.findAllByAttemptIdOrderByPosition(attempt.getId());
        var saved = answersFor(rows);
        var pinned = versions.findAllById(rows.stream().map(AttemptQuestion::getQuestionVersionId).toList()).stream()
            .collect(Collectors.toMap(QuestionVersion::getId, Function.identity()));
        boolean submitted = "SUBMITTED".equals(attempt.getStatus());
        var content = rows.stream().map(row -> mapper.question(row, pinned.get(row.getQuestionVersionId()),
            saved.get(row.getId()), submitted)).toList();
        return new AttemptDetail(attempt.getId(), attempt.getStatus(), config(attempt).path("currentPosition").asInt(1),
            questions.findLevelNames(attempt.getId()), content, submitted ? summary(attempt, rows.size(), saved) : null);
    }

    private Map<UUID, AttemptAnswer> answersFor(List<AttemptQuestion> rows) {
        return answers.findAllById(rows.stream().map(AttemptQuestion::getId).toList()).stream()
            .collect(Collectors.toMap(AttemptAnswer::getAttemptQuestionId, Function.identity()));
    }

    private static AttemptDetail.Summary summary(Attempt attempt, int count, Map<UUID, AttemptAnswer> answers) {
        var counts = new EnumMap<GradingStatus, Long>(GradingStatus.class);
        answers.values().stream().filter(AttemptAnswer::isConfirmed)
            .forEach(answer -> counts.merge(answer.getGradingStatus(), 1L, Long::sum));
        long correct = counts.getOrDefault(GradingStatus.CORRECT, 0L);
        long incorrect = counts.getOrDefault(GradingStatus.INCORRECT, 0L);
        long partial = counts.getOrDefault(GradingStatus.PARTIALLY_CORRECT, 0L);
        var percentage = attempt.getEarnedScore().movePointRight(2).divide(attempt.getMaxScore(), 2,
            RoundingMode.HALF_UP);
        return new AttemptDetail.Summary(attempt.getId(), attempt.getStatus(), attempt.getFinishedAt(),
            attempt.getEarnedScore(), attempt.getMaxScore(), percentage, correct, incorrect, partial,
            count - correct - incorrect - partial);
    }

    private ObjectNode config(Attempt attempt) {
        return (ObjectNode) json.readTree(attempt.getConfigSnapshot());
    }

    private UUID owner(String token) {
        // The guest lookup takes a row lock held until this operation commits.
        return guests.resolveCurrentGuestId(token).orElseThrow(() ->
            error(HttpStatus.UNAUTHORIZED, "GUEST_SESSION_REQUIRED", "Hãy khởi tạo phiên khách."));
    }

    private Attempt owned(String token, UUID id) {
        return attempts.findByIdAndGuestSessionId(id, owner(token)).orElseThrow(() ->
            error(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND", "Không tìm thấy bài luyện."));
    }

    private AttemptQuestion questionRow(UUID id, UUID questionId) {
        return questions.findByIdAndAttemptId(questionId, id).orElseThrow(() ->
            error(HttpStatus.NOT_FOUND, "QUESTION_NOT_FOUND", "Không tìm thấy câu hỏi trong bài luyện."));
    }

    private QuestionVersion version(AttemptQuestion row) {
        return versions.findById(row.getQuestionVersionId()).orElseThrow();
    }

    private static void requireNotCancelled(Attempt attempt) {
        if ("CANCELLED".equals(attempt.getStatus())) {
            throw error(HttpStatus.CONFLICT, "ATTEMPT_CLOSED", "Bài luyện đã hủy.");
        }
    }

    private static void requireInProgress(Attempt attempt) {
        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            throw error(HttpStatus.CONFLICT, "ATTEMPT_CLOSED", "Bài luyện đã kết thúc.");
        }
    }

    private static void validateAnswer(JsonNode payload, QuestionResponse question) {
        String field = AttemptMapper.answerField(question.type());
        var value = payload.path(field);
        if (!payload.isObject() || payload.size() != 1 || !value.isString()
            || (question.type() == QuestionType.SINGLE_CHOICE
                && question.options().stream().noneMatch(option -> option.id().equals(value.asString())))) {
            throw error(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_ANSWER", "Đáp án không đúng cấu trúc câu hỏi.");
        }
    }

    private static ErrorResponseException error(HttpStatus status, String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return new ErrorResponseException(status, problem, null);
    }
}
