package com.chineselearning.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

public final class AttemptUpdate {
    private AttemptUpdate() {
    }

    public record Answer(@NotNull JsonNode answer, @NotNull @Min(0) Integer revision) {
    }

    public record Flag(@NotNull Boolean flagged) {
    }

    public record Progress(@NotNull @Min(1) Integer position) {
    }
}
