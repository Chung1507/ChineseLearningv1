package com.chineselearning.service;

import java.util.Optional;
import java.util.UUID;

import com.chineselearning.dto.request.AttemptUpdate;
import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.request.RetryAttempt;
import com.chineselearning.dto.response.AttemptDetail;
import com.chineselearning.dto.response.AttemptResponse;

public interface AttemptService {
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
