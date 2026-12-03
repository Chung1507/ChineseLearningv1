package com.chineselearning.service;

import java.util.UUID;

import com.chineselearning.dto.response.ResultReport;

public interface ResultReportService {
    ResultReport get(String guestToken, UUID attemptId);
}
