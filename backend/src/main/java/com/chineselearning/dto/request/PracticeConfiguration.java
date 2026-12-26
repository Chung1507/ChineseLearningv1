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
    @NotNull @Pattern(regexp = "PRACTICE|TEST") String mode,
    @NotNull @Valid Scope scope,
    @NotEmpty Set<@NotNull @Pattern(regexp = "VOCABULARY|LISTENING|WRITING|GRAMMAR|READING") String> skills,
    @NotNull @Min(1) @Max(200) Integer questionCount,
    @Min(1) @Max(180) Integer durationMinutes,
    java.util.Map<String, @NotNull @Min(1) @Max(200) Integer> allocation,
    Boolean browserMandarin
) {
    public PracticeConfiguration(String mode, Scope scope, Set<String> skills, Integer questionCount) {
        this(mode, scope, skills, questionCount, null, null, false);
    }
    public PracticeConfiguration(String mode, Scope scope, Set<String> skills, Integer questionCount,
                                 Integer durationMinutes, java.util.Map<String, Integer> allocation) {
        this(mode, scope, skills, questionCount, durationMinutes, allocation, false);
    }

    public record Scope(Set<@NotNull UUID> levelIds, Set<@NotNull UUID> lessonIds, Set<@NotNull UUID> itemIds) {
        public Scope {
            levelIds = levelIds == null ? Set.of() : levelIds;
            lessonIds = lessonIds == null ? Set.of() : lessonIds;
            itemIds = itemIds == null ? Set.of() : itemIds;
        }
    }
}
