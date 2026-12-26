package com.chineselearning.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.entity.QuestionType;

public interface QuestionBankService {
    List<QuestionResponse> findPublishedForSkills(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds,
                                                   Set<String> skills);

    List<QuestionResponse> findPublishedRetry(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds,
                                              Set<UUID> questionIds);
    List<QuestionResponse> findPublishedVocabulary(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds);

    // Empty sets leave the corresponding filter unrestricted.
    List<QuestionResponse> findPublished(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds,
                                         Set<QuestionType> types);
}
