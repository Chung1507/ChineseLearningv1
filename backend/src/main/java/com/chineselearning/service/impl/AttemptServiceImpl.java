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

import com.chineselearning.common.Accounts;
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
import com.chineselearning.entity.QuestionVersion;
import com.chineselearning.grading.GradingStatus;
import com.chineselearning.grading.AdvancedGrading;
import com.chineselearning.grading.AnswerInput;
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
import org.springframework.data.domain.PageRequest;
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
    private final Accounts accounts;
    private final com.chineselearning.service.SystemSettings settings;
    private final TestGenerationService generation;
    private final AttemptRepository attempts;
    private final AttemptQuestionRepository questions;
    private final QuestionVersionRepository versions;
    private final ObjectMapper json;
    private final AttemptAnswerRepository answers;
    private final GradingService grading;
    private final AttemptMapper mapper;
    private final QuestionBankService bank;
    private final com.chineselearning.service.ListeningAudio audio;

    public AttemptServiceImpl(GuestSessionService guests, Accounts accounts,
                              com.chineselearning.service.SystemSettings settings, TestGenerationService generation,
                              AttemptRepository attempts, AttemptQuestionRepository questions,
                              QuestionVersionRepository versions, ObjectMapper json, AttemptAnswerRepository answers,
                              GradingService grading, AttemptMapper mapper, QuestionBankService bank, com.chineselearning.service.ListeningAudio audio) {
        this.guests = guests;
        this.accounts = accounts;
        this.settings = settings;
        this.generation = generation;
        this.attempts = attempts;
        this.questions = questions;
        this.versions = versions;
        this.json = json;
        this.answers = answers;
        this.grading = grading;
        this.mapper = mapper;
        this.bank = bank;
        this.audio = audio;
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptResponse create(String guestToken, PracticeConfiguration config) {
        var owner = owner(guestToken);
        var policy = settings.read(false);
        checkLimits(config.questionCount(), config.durationMinutes(), policy.policy());
        enforceActiveLimit(owner, policy.policy().activeAttemptLimit());
        return persist(owner, config.mode(), config.durationMinutes(), json.valueToTree(config), generation.generate(config), policy);
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptResponse retry(String token, UUID id, RetryAttempt input) {
        var owner = owner(token);
        Attempt original = owned(owner, id);
        if (!original.hasResult()) {
            throw error(HttpStatus.CONFLICT, "RESULT_NOT_READY", "Hãy nộp bài trước khi luyện lại.");
        }
        var policy = settings.read(false);
        enforceActiveLimit(owner, policy.policy().activeAttemptLimit());
        var rows = questions.findAllByAttemptIdOrderByPosition(id);
        var saved = answersFor(rows);
        var pinned = versions.findAllById(rows.stream().map(AttemptQuestion::getQuestionVersionId).toList()).stream()
            .collect(Collectors.toMap(QuestionVersion::getId, QuestionVersion::getQuestionId));
        var requested = new LinkedHashSet<UUID>();
        for (var row : rows) {
            var answer = saved.get(row.getId());
            if (input.mode() == RetryAttempt.Mode.ALL_QUESTIONS
                || (answer != null && answer.isConfirmed() && (answer.getGradingStatus() == GradingStatus.INCORRECT || answer.getGradingStatus() == GradingStatus.PARTIALLY_CORRECT))) {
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
            .stream().filter(question -> !"LISTENING".equals(question.skill())
                || audio.available(question.stimulusId(), config.path("browserMandarin").asBoolean(false)))
            .collect(Collectors.toMap(QuestionResponse::questionId, Function.identity()));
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
        config.put("mode", "PRACTICE");
        config.remove("durationMinutes");
        config.remove("allocation");
        checkLimits(selected.size(), null, policy.policy());
        return persist(owner, "PRACTICE", null, config, selected, policy);
    }

    private void enforceActiveLimit(Owner owner, int activeLimit) {
        var active = activeAttempts(owner);
        int limit = owner.user() ? activeLimit : 1;
        if (active.size() >= limit) {
            var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                owner.user() ? "Bạn đã đạt giới hạn bài đang làm. Hãy hoàn thành hoặc hủy một bài."
                    : "Bạn đã có một bài luyện đang làm.");
            problem.setProperty("code", owner.user() ? "ACTIVE_ATTEMPT_LIMIT" : "ACTIVE_ATTEMPT_EXISTS");
            problem.setProperty("attemptId", active.getFirst().getId());
            throw new ErrorResponseException(HttpStatus.CONFLICT, problem, null);
        }
    }

    private List<Attempt> activeAttempts(Owner owner) {
        var active = owner.user()
            ? attempts.findAllByUserIdAndStatusOrderByStartedAtDescIdDesc(owner.id(), "IN_PROGRESS")
            : attempts.findByGuestSessionIdAndStatus(owner.id(), "IN_PROGRESS").stream().toList();
        active.forEach(this::expireIfDue);
        attempts.flush();
        return active.stream().filter(attempt -> "IN_PROGRESS".equals(attempt.getStatus())).toList();
    }

    private AttemptResponse persist(Owner owner, String mode, Integer durationMinutes, ObjectNode config,
                                    List<QuestionResponse> selected, com.chineselearning.service.SystemSettings.Snapshot policy) {
        var versionIds = selected.stream().map(QuestionResponse::questionVersionId).toArray(UUID[]::new);
        var labels = versions.findContextLabels(versionIds).stream()
            .collect(Collectors.toMap(ContextLabels::getVersionId, ContextLabels::getLabels));
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        config.set("rules", json.valueToTree(policy));
        var attempt = new Attempt(owner.user() ? null : owner.id(), mode, json.writeValueAsString(config), selected.size(), now);
        if (owner.user()) {
            attempt.claim(owner.id());
        }
        if (durationMinutes != null) {
            attempt.setDeadline(now.plus(durationMinutes, ChronoUnit.MINUTES));
        }
        attempts.save(attempt);
        var rows = new ArrayList<AttemptQuestion>(selected.size());
        for (int index = 0; index < selected.size(); index++) {
            var question = selected.get(index);
            var context = Map.of("question", question.withShuffledResponseChoices(), "labels", json.readTree(labels.get(question.questionVersionId())));
            rows.add(new AttemptQuestion(attempt.getId(), question.questionVersionId(), index + 1,
                json.writeValueAsString(context)));
        }
        questions.saveAll(rows);
        return new AttemptResponse(attempt.getId(), attempt.getStatus(), selected.size());
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptResponse.Availability preview(String token, PracticeConfiguration config) {
        owner(token);
        checkLimits(config.questionCount(), config.durationMinutes(), settings.read(false).policy());
        return generation.preview(config);
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public Optional<AttemptDetail> active(String token) {
        return activeAttempts(owner(token)).stream().findFirst().map(this::detail);
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptDetail get(String token, UUID id) {
        Attempt attempt = owned(token, id);
        requireNotCancelled(attempt);
        return detail(attempt);
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptDetail.Question question(String token, UUID id, UUID questionId) {
        Attempt attempt = owned(token, id);
        requireNotCancelled(attempt);
        var row = questionRow(id, questionId);
        return mapper.question(row, version(row), answers.findById(questionId).orElse(null),
            attempt.hasResult());
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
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
        validateAnswer(payload, mapper.content(row, version), "TEST".equals(attempt.getMode()));
        if (answer.getAnswerData() != null && json.readTree(answer.getAnswerData()).equals(payload)) {
            return mapper.question(row, version, answer, false);
        }
        if (answer.getRevision() != input.revision()) {
            throw error(HttpStatus.CONFLICT, "STALE_ANSWER", "Đáp án đã thay đổi. Hãy tải lại câu hỏi.");
        }
        Instant now = requireInProgress(attempt);
        answer.save(json.writeValueAsString(payload), now);
        answer = answers.save(answer);
        attempt.touch(now);
        return mapper.question(row, version, answer, false);
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptDetail.Feedback confirm(String token, UUID id, UUID questionId) {
        Attempt attempt = owned(token, id);
        requireNotCancelled(attempt);
        if ("TEST".equals(attempt.getMode())) {
            throw error(HttpStatus.CONFLICT, "CONFIRM_DISABLED", "Kiểm tra chỉ chấm điểm sau khi kết thúc.");
        }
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
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptDetail.Progress saveProgress(String token, UUID id, int position) {
        Attempt attempt = owned(token, id);
        if (!questions.existsByAttemptIdAndPosition(id, position)) {
            throw error(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_POSITION", "Vị trí không thuộc bài luyện.");
        }
        ObjectNode config = config(attempt);
        config.put("currentPosition", position);
        attempt.saveProgress(json.writeValueAsString(config), requireInProgress(attempt));
        return new AttemptDetail.Progress(position);
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptDetail.Summary submit(String token, UUID id) {
        Attempt attempt = owned(token, id);
        requireNotCancelled(attempt);
        if (!attempt.hasResult()) {
            close(attempt, Instant.now().truncatedTo(ChronoUnit.MICROS));
        }
        var rows = questions.findAllByAttemptIdOrderByPosition(id);
        return summary(attempt, rows.size(), answersFor(rows));
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public void cancel(String token, UUID id) {
        Attempt attempt = owned(token, id);
        attempt.cancel(requireInProgress(attempt));
    }

    private static void checkLimits(int questionCount, Integer durationMinutes, com.chineselearning.service.SystemSettings.Policy policy) {
        if (questionCount > policy.maxQuestions() || (durationMinutes != null && durationMinutes > policy.maxTestMinutes())) {
            var failure = error(HttpStatus.UNPROCESSABLE_CONTENT, "SYSTEM_ATTEMPT_LIMIT", "Số câu hoặc thời gian vượt giới hạn hiện hành.");
            failure.getBody().setProperty("maxQuestions", policy.maxQuestions());
            failure.getBody().setProperty("maxTestMinutes", policy.maxTestMinutes());
            throw failure;
        }
    }

    @Override
    public void expireScheduled(UUID ownerId, boolean user) {
        activeAttempts(new Owner(ownerId, user));
    }

    private void expireIfDue(Attempt attempt) {
        if ("IN_PROGRESS".equals(attempt.getStatus()) && attempt.getExpiresAt() != null
            && !Instant.now().isBefore(attempt.getExpiresAt())) {
            close(attempt, attempt.getExpiresAt());
        }
    }

    private void close(Attempt attempt, Instant now) {
        var rows = questions.findAllByAttemptIdOrderByPosition(attempt.getId());
        var saved = answersFor(rows);
        boolean expired = attempt.getExpiresAt() != null && !now.isBefore(attempt.getExpiresAt());
        Instant finished = expired ? attempt.getExpiresAt() : now;
        if ("TEST".equals(attempt.getMode())) {
            for (var row : rows) {
                var answer = saved.get(row.getId());
                if (answer == null || answer.isConfirmed() || (expired && !answer.getSavedAt().isBefore(finished))) {
                    continue;
                }
                var payload = json.readTree(answer.getAnswerData());
                if (!AdvancedGrading.empty(payload.path(version(row).getType().answerField()))) {
                    answer.confirm(grading.grade(new GradingRequest(row.getQuestionVersionId(),
                        payload, row.getMaxScore())), finished);
                }
            }
        }
        var earned = saved.values().stream().filter(AttemptAnswer::isConfirmed)
            .map(AttemptAnswer::getEarnedScore).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4);
        var maximum = rows.stream().map(AttemptQuestion::getMaxScore).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (expired) {
            attempt.expire(earned, maximum);
        } else {
            attempt.submit(earned, maximum, finished);
        }
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptDetail.Question flag(String token, UUID id, UUID questionId, boolean flagged) {
        var attempt = owned(token, id);
        var row = questionRow(id, questionId);
        attempt.touch(requireInProgress(attempt));
        row.setFlagged(flagged);
        return mapper.question(row, version(row), answers.findById(questionId).orElse(null), false);
    }

    @Override
    @Transactional
    public Optional<UUID> guestActive(String token) {
        requireAccount();
        return guests.resolveCurrentGuestId(token).flatMap(guest ->
            activeAttempts(new Owner(guest, false)).stream().findFirst().map(Attempt::getId));
    }

    @Override
    @Transactional(noRollbackFor = AttemptClosed.class)
    public AttemptDetail claim(String token, UUID id) {
        var account = requireAccount();
        var alreadyOwned = attempts.findByIdAndUserId(id, account.id());
        if (alreadyOwned.isPresent()) {
            expireIfDue(alreadyOwned.get());
            return detail(alreadyOwned.get());
        }
        var guest = guests.resolveCurrentGuestId(token).orElseThrow(AttemptServiceImpl::notFound);
        var attempt = owned(new Owner(guest, false), id);
        requireInProgress(attempt);
        enforceActiveLimit(new Owner(account.id(), true), settings.read(false).policy().activeAttemptLimit());
        requireInProgress(attempt);
        attempt.claim(account.id());
        return detail(attempt);
    }

    @Override
    @Transactional
    public AttemptDetail.History history(String status, int page) {
        if (page < 0 || page > 10000 || (status != null &&
            !List.of("IN_PROGRESS", "SUBMITTED", "EXPIRED", "CANCELLED").contains(status))) {
            throw error(HttpStatus.BAD_REQUEST, "INVALID_HISTORY_FILTER", "Bộ lọc lịch sử không hợp lệ.");
        }
        var owner = new Owner(requireAccount().id(), true);
        activeAttempts(owner);
        var pagination = PageRequest.of(page, 20);
        var slice = status == null ? attempts.findAllByUserIdOrderByStartedAtDescIdDesc(owner.id(), pagination)
            : attempts.findAllByUserIdAndStatusOrderByStartedAtDescIdDesc(owner.id(), status, pagination);
        return new AttemptDetail.History(slice.map(attempt -> new AttemptDetail.ListItem(attempt.getId(),
            attempt.getMode(), attempt.getStatus(), attempt.getStartedAt(), attempt.getExpiresAt(),
            attempt.getFinishedAt(), attempt.getEarnedScore(), attempt.getMaxScore())).getContent(), slice.hasNext());
    }

    private AttemptDetail detail(Attempt attempt) {
        var rows = questions.findAllByAttemptIdOrderByPosition(attempt.getId());
        var saved = answersFor(rows);
        var pinned = versions.findAllById(rows.stream().map(AttemptQuestion::getQuestionVersionId).toList()).stream()
            .collect(Collectors.toMap(QuestionVersion::getId, Function.identity()));
        boolean submitted = attempt.hasResult();
        var content = rows.stream().map(row -> mapper.question(row, pinned.get(row.getQuestionVersionId()),
            saved.get(row.getId()), submitted)).toList();
        return new AttemptDetail(attempt.getId(), attempt.getStatus(), config(attempt).path("currentPosition").asInt(1),
            questions.findLevelNames(attempt.getId()), content, submitted ? summary(attempt, rows.size(), saved) : null,
            attempt.getMode(), attempt.getExpiresAt(), Instant.now());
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

    private record Owner(UUID id, boolean user) {}

    private Accounts.Account requireAccount() {
        return accounts.current(true).orElseThrow(() ->
            error(HttpStatus.UNAUTHORIZED, "LOGIN_REQUIRED", "Hãy đăng nhập."));
    }

    private Owner owner(String token) {
        // Each owner row is locked until the surrounding transaction ends.
        return accounts.current(true).map(account -> new Owner(account.id(), true)).orElseGet(() ->
            new Owner(guests.resolveCurrentGuestId(token).orElseThrow(() ->
                error(HttpStatus.UNAUTHORIZED, "GUEST_SESSION_REQUIRED", "Hãy khởi tạo phiên khách.")), false));
    }

    @Override
    @Transactional
    public Attempt owned(String token, UUID id) {
        return owned(owner(token), id);
    }

    private Attempt owned(Owner owner, UUID id) {
        var attempt = (owner.user() ? attempts.findByIdAndUserId(id, owner.id())
            : attempts.findByIdAndGuestSessionId(id, owner.id())).orElseThrow(AttemptServiceImpl::notFound);
        expireIfDue(attempt);
        return attempt;
    }

    private static ErrorResponseException notFound() {
        return error(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND", "Không tìm thấy bài luyện.");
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

    private Instant requireInProgress(Attempt attempt) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        if ("IN_PROGRESS".equals(attempt.getStatus()) && attempt.getExpiresAt() != null
                && !now.isBefore(attempt.getExpiresAt())) {
            close(attempt, now);
        }
        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            throw new AttemptClosed();
        }
        return now;
    }

    private static final class AttemptClosed extends ErrorResponseException {
        private AttemptClosed() {
            super(HttpStatus.CONFLICT, ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Bài luyện đã kết thúc."), null);
            getBody().setProperty("code", "ATTEMPT_CLOSED");
        }
    }

    private static void validateAnswer(JsonNode payload, QuestionResponse question, boolean test) {
        if (!AnswerInput.valid(payload, question, test)) {
            throw error(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_ANSWER", "Đáp án không đúng cấu trúc câu hỏi.");
        }
    }

    private static ErrorResponseException error(HttpStatus status, String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return new ErrorResponseException(status, problem, null);
    }
}
