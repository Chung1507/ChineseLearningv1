package com.chineselearning.dto.response;

import java.util.UUID;

public record AttemptResponse(UUID attemptId, String status, int questionCount) {
    public record Availability(int availableCount, boolean sufficient) {
    }
}
