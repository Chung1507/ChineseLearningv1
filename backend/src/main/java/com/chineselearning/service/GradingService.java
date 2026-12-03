package com.chineselearning.service;

import com.chineselearning.dto.request.GradingRequest;
import com.chineselearning.grading.GradingResult;

public interface GradingService {
    GradingResult grade(GradingRequest request);
}
