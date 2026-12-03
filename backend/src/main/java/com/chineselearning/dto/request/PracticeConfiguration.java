package com.chineselearning.dto.request;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record PracticeConfiguration(
    @NotNull @Pattern(regexp = "PRACTICE") String mode,
    @NotNull @Valid Scope scope,
    @NotEmpty Set<@NotNull @Pattern(regexp = "VOCABULARY") String> skills,
    @NotNull @Min(1) @Max(200) Integer questionCount
) {
    public record Scope(Set<@NotNull UUID> levelIds, Set<@NotNull UUID> lessonIds, Set<@NotNull UUID> itemIds) {
        public Scope {
            levelIds = levelIds == null ? Set.of() : levelIds;
            lessonIds = lessonIds == null ? Set.of() : lessonIds;
            itemIds = itemIds == null ? Set.of() : itemIds;
        }
    }
}
