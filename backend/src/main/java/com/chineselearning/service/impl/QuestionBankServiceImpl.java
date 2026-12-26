package com.chineselearning.service.impl;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.entity.QuestionType;
import com.chineselearning.grading.GradingStrategy;
import com.chineselearning.mapper.QuestionMapper;
import com.chineselearning.repository.QuestionVersionRepository;
import com.chineselearning.service.QuestionBankService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class QuestionBankServiceImpl implements QuestionBankService {
    private static final Set<QuestionType> PRACTICE_TYPES = EnumSet.allOf(QuestionType.class);
    private final QuestionVersionRepository versions;
    private final QuestionMapper mapper;
    private final Set<QuestionType> supportedTypes = EnumSet.noneOf(QuestionType.class);

    public QuestionBankServiceImpl(QuestionVersionRepository versions, QuestionMapper mapper,
                                   Collection<GradingStrategy> strategies) {
        this.versions = versions;
        this.mapper = mapper;
        strategies.forEach(strategy -> supportedTypes.add(strategy.type()));
        supportedTypes.addAll(com.chineselearning.grading.AdvancedGrading.TYPES);
    }

    @Override
    public List<QuestionResponse> findPublishedVocabulary(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds) {
        return findPublished(levelIds, lessonIds, itemIds, PRACTICE_TYPES, Set.of("VOCABULARY"), Set.of());
    }

    @Override
    public List<QuestionResponse> findPublishedRetry(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds,
                                                     Set<UUID> questionIds) {
        return questionIds.isEmpty() ? List.of()
            : findPublished(levelIds, lessonIds, itemIds, PRACTICE_TYPES, Set.of(), questionIds);
    }

    @Override
    public List<QuestionResponse> findPublished(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds,
                                                Set<QuestionType> types) {
        return findPublished(levelIds, lessonIds, itemIds, types, Set.of(), Set.of());
    }

    @Override
    public List<QuestionResponse> findPublishedForSkills(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds,
                                                          Set<String> skills) {
        return findPublished(levelIds, lessonIds, itemIds, PRACTICE_TYPES, skills, Set.of());
    }

    private List<QuestionResponse> findPublished(Set<UUID> levelIds, Set<UUID> lessonIds, Set<UUID> itemIds,
                                                 Set<QuestionType> types, Set<String> skills, Set<UUID> questionIds) {
        String[] supported = supportedTypes.stream()
            .filter(type -> types.isEmpty() || types.contains(type))
            .map(QuestionType::name)
            .toArray(String[]::new);

        return versions.findPublished(levelIds.toArray(UUID[]::new), lessonIds.toArray(UUID[]::new),
            itemIds.toArray(UUID[]::new), supported, skills.toArray(String[]::new), questionIds.toArray(UUID[]::new))
            .stream().map(mapper::toResponse).toList();
    }
}
