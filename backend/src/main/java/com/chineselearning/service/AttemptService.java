package com.chineselearning.service;

import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.response.AttemptResponse;

public interface AttemptService {
    AttemptResponse create(String guestToken, PracticeConfiguration config);
}
