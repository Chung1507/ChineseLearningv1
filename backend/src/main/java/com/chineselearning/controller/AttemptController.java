package com.chineselearning.controller;

import java.util.UUID;

import com.chineselearning.dto.request.AttemptUpdate;
import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.request.RetryAttempt;
import com.chineselearning.dto.response.AttemptDetail;
import com.chineselearning.dto.response.AttemptResponse;
import com.chineselearning.dto.response.AttemptResponse.Availability;
import com.chineselearning.dto.response.ResultReport;
import com.chineselearning.service.AttemptService;
import com.chineselearning.service.ResultReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import static com.chineselearning.controller.GuestSessionController.COOKIE_NAME;

@RestController
@RequestMapping("/api/v1/attempts")
public class AttemptController {
    private final AttemptService attempts;
    private final ResultReportService reports;

    public AttemptController(AttemptService attempts, ResultReportService reports) {
        this.attempts = attempts;
        this.reports = reports;
    }

    @GetMapping("/{id}/result")
    public ResultReport result(@CookieValue(name = COOKIE_NAME, required = false) String token, @PathVariable UUID id) {
        return reports.get(token, id);
    }

    @PostMapping("/{id}/retry")
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResponse retry(@CookieValue(name = COOKIE_NAME, required = false) String token, @PathVariable UUID id,
                                 @Valid @RequestBody RetryAttempt input) {
        return attempts.retry(token, id, input);
    }

    record WrongRetry(java.util.Set<UUID> acceptedUnavailableIds) {}

    @PostMapping("/{id}/retry-wrong")
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResponse retryWrong(@CookieValue(name = COOKIE_NAME, required = false) String token,
                                      @PathVariable UUID id, @RequestBody(required = false) WrongRetry retry) {
        return attempts.retry(token, id, new RetryAttempt(RetryAttempt.Mode.INCORRECT_ONLY,
            retry == null ? null : retry.acceptedUnavailableIds()));
    }

    @PostMapping("/preview")
    public Availability preview(@CookieValue(name = COOKIE_NAME, required = false) String token,
                                @Valid @RequestBody PracticeConfiguration config) {
        return attempts.preview(token, config);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResponse create(
        @CookieValue(name = COOKIE_NAME, required = false) String token,
        @Valid @RequestBody PracticeConfiguration config
    ) {
        return attempts.create(token, config);
    }

    @GetMapping("/active")
    public ResponseEntity<AttemptDetail> active(@CookieValue(name = COOKIE_NAME, required = false) String token) {
        return attempts.active(token).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping
    public AttemptDetail.History history(@RequestParam(required = false) String status,
                                         @RequestParam(defaultValue = "0") int page) {
        return attempts.history(status, page);
    }

    @GetMapping("/guest-active")
    public ResponseEntity<UUID> guestActive(@CookieValue(name = COOKIE_NAME, required = false) String token) {
        return attempts.guestActive(token).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/{id}/claim")
    public AttemptDetail claim(@CookieValue(name = COOKIE_NAME, required = false) String token, @PathVariable UUID id) {
        return attempts.claim(token, id);
    }

    @PutMapping("/{id}/questions/{questionId}/flag")
    public AttemptDetail.Question flag(@CookieValue(name = COOKIE_NAME, required = false) String token,
                                       @PathVariable UUID id, @PathVariable UUID questionId,
                                       @Valid @RequestBody AttemptUpdate.Flag input) {
        return attempts.flag(token, id, questionId, input.flagged());
    }

    @GetMapping("/{id}")
    public AttemptDetail get(@CookieValue(name = COOKIE_NAME, required = false) String token,
                             @PathVariable UUID id) {
        return attempts.get(token, id);
    }

    @GetMapping("/{id}/questions/{questionId}")
    public AttemptDetail.Question question(@CookieValue(name = COOKIE_NAME, required = false) String token,
                                          @PathVariable UUID id, @PathVariable UUID questionId) {
        return attempts.question(token, id, questionId);
    }

    @PutMapping("/{id}/answers/{questionId}")
    public AttemptDetail.Question saveAnswer(@CookieValue(name = COOKIE_NAME, required = false) String token,
                                             @PathVariable UUID id, @PathVariable UUID questionId,
                                             @Valid @RequestBody AttemptUpdate.Answer input) {
        return attempts.saveAnswer(token, id, questionId, input);
    }

    @PostMapping("/{id}/answers/{questionId}/confirm")
    public AttemptDetail.Feedback confirm(@CookieValue(name = COOKIE_NAME, required = false) String token,
                                          @PathVariable UUID id, @PathVariable UUID questionId) {
        return attempts.confirm(token, id, questionId);
    }

    @PutMapping("/{id}/progress")
    public AttemptDetail.Progress saveProgress(@CookieValue(name = COOKIE_NAME, required = false) String token,
                                               @PathVariable UUID id,
                                               @Valid @RequestBody AttemptUpdate.Progress input) {
        return attempts.saveProgress(token, id, input.position());
    }

    @PostMapping("/{id}/submit")
    public AttemptDetail.Summary submit(@CookieValue(name = COOKIE_NAME, required = false) String token,
                                        @PathVariable UUID id) {
        return attempts.submit(token, id);
    }

    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@CookieValue(name = COOKIE_NAME, required = false) String token, @PathVariable UUID id) {
        attempts.cancel(token, id);
    }
}
