package com.chineselearning.service;

import java.util.Optional;
import java.util.UUID;

import com.chineselearning.dto.request.AttemptUpdate;
import com.chineselearning.entity.Attempt;
import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.request.RetryAttempt;
import com.chineselearning.dto.response.AttemptDetail;
import com.chineselearning.dto.response.AttemptResponse;

public interface AttemptService {
    // Internal maintenance entry point. The caller holds the owner row lock within a transaction.
    void expireScheduled(UUID ownerId, boolean user);
    Attempt owned(String token, UUID id);
    Optional<UUID> guestActive(String token);
    AttemptDetail claim(String token, UUID id);
    AttemptDetail.History history(String status, int page);
    AttemptDetail.Question flag(String token, UUID id, UUID questionId, boolean flagged);

    AttemptResponse create(String guestToken, PracticeConfiguration config);
    AttemptResponse retry(String guestToken, UUID id, RetryAttempt input);
    AttemptResponse.Availability preview(String guestToken, PracticeConfiguration config);
    Optional<AttemptDetail> active(String guestToken);
    AttemptDetail get(String guestToken, UUID id);
    AttemptDetail.Question question(String guestToken, UUID id, UUID questionId);
    AttemptDetail.Question saveAnswer(String guestToken, UUID id, UUID questionId, AttemptUpdate.Answer input);
    AttemptDetail.Feedback confirm(String guestToken, UUID id, UUID questionId);
    AttemptDetail.Progress saveProgress(String guestToken, UUID id, int position);
    AttemptDetail.Summary submit(String guestToken, UUID id);
    void cancel(String guestToken, UUID id);
}
