package com.chineselearning.dto.request;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record RetryAttempt(@NotNull Mode mode, Set<@NotNull UUID> acceptedUnavailableIds) {
    public RetryAttempt {
        acceptedUnavailableIds = acceptedUnavailableIds == null ? Set.of() : acceptedUnavailableIds;
    }

    public enum Mode { INCORRECT_ONLY, ALL_QUESTIONS }
}
