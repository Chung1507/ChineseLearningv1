package com.chineselearning.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.response.AttemptResponse;
import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.entity.Attempt;
import com.chineselearning.entity.AttemptQuestion;
import com.chineselearning.repository.AttemptQuestionRepository;
import com.chineselearning.repository.AttemptRepository;
import com.chineselearning.repository.QuestionVersionRepository;
import com.chineselearning.repository.QuestionVersionRepository.ContextLabels;
import com.chineselearning.service.AttemptService;
import com.chineselearning.service.GuestSessionService;
import com.chineselearning.service.TestGenerationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;
import tools.jackson.databind.ObjectMapper;

@Service
public class AttemptServiceImpl implements AttemptService {
    private final GuestSessionService guests;
    private final TestGenerationService generation;
    private final AttemptRepository attempts;
    private final AttemptQuestionRepository questions;
    private final QuestionVersionRepository versions;
    private final ObjectMapper json;

    public AttemptServiceImpl(GuestSessionService guests, TestGenerationService generation,
                              AttemptRepository attempts, AttemptQuestionRepository questions,
                              QuestionVersionRepository versions, ObjectMapper json) {
        this.guests = guests;
        this.generation = generation;
        this.attempts = attempts;
        this.questions = questions;
        this.versions = versions;
        this.json = json;
    }

    @Override
    @Transactional
    public AttemptResponse create(String guestToken, PracticeConfiguration config) {
        // Guest lookup locks the owner row through this transaction, including the INSERTs.
        var owner = guests.resolveCurrentGuestId(guestToken).orElseThrow(() -> {
            var problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Hãy khởi tạo phiên khách.");
            problem.setProperty("code", "GUEST_SESSION_REQUIRED");
            return new ErrorResponseException(HttpStatus.UNAUTHORIZED, problem, null);
        });
        attempts.findByGuestSessionIdAndStatus(owner, "IN_PROGRESS").ifPresent(attempt -> {
            var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Bạn đã có một bài luyện đang làm.");
            problem.setProperty("code", "ACTIVE_ATTEMPT_EXISTS");
            problem.setProperty("attemptId", attempt.getId());
            throw new ErrorResponseException(HttpStatus.CONFLICT, problem, null);
        });

        var selected = generation.generate(config);
        var versionIds = selected.stream().map(QuestionResponse::questionVersionId).toArray(UUID[]::new);
        var labels = versions.findContextLabels(versionIds).stream()
            .collect(Collectors.toMap(ContextLabels::getVersionId, ContextLabels::getLabels));
        var attempt = attempts.save(new Attempt(owner, config.mode(), json.writeValueAsString(config),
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
}
