package com.chineselearning.service;

import java.util.List;

import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.response.AttemptResponse.Availability;
import com.chineselearning.dto.response.QuestionResponse;

public interface TestGenerationService {
    Availability preview(PracticeConfiguration config);
    List<QuestionResponse> generate(PracticeConfiguration config);
}
