package com.chineselearning.service.impl;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.chineselearning.dto.request.GradingRequest;
import com.chineselearning.entity.QuestionType;
import com.chineselearning.exception.InvalidQuestionDataException;
import com.chineselearning.grading.GradingResult;
import com.chineselearning.grading.AdvancedGrading;
import com.chineselearning.grading.GradingStrategy;
import com.chineselearning.mapper.QuestionMapper;
import com.chineselearning.repository.QuestionVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chineselearning.service.GradingService;

@Service
@Transactional(readOnly = true)
public class GradingServiceImpl implements GradingService {
    private final QuestionVersionRepository versions;
    private final QuestionMapper mapper;
    private final Map<QuestionType, GradingStrategy> strategies = new EnumMap<>(QuestionType.class);

    public GradingServiceImpl(QuestionVersionRepository versions, QuestionMapper mapper,
                              List<GradingStrategy> strategies) {
        this.versions = versions;
        this.mapper = mapper;
        for (GradingStrategy strategy : strategies) {
            if (this.strategies.putIfAbsent(strategy.type(), strategy) != null) {
                throw new IllegalStateException("Duplicate grading strategy: " + strategy.type());
            }
        }
    }

    @Override
    public GradingResult grade(GradingRequest request) {
        // Grade the pinned version even after a release is retired.
        var version = versions.findById(request.questionVersionId())
            .orElseThrow(() -> new InvalidQuestionDataException("Question version does not exist: " + request.questionVersionId()));
        mapper.requireSupportedSchema(version);
        if (AdvancedGrading.TYPES.contains(version.getType())) {
            return AdvancedGrading.grade(version.getType(), mapper.readObject(version.getAnswerKey(), "answer key"),
                request.answer(), request.maxScore());
        }
        GradingStrategy strategy = strategies.get(version.getType());
        if (strategy == null) {
            throw new InvalidQuestionDataException("Grading is not supported for question type " + version.getType());
        }
        return strategy.grade(mapper.readObject(version.getPrompt(), "prompt"),
            mapper.readObject(version.getAnswerKey(), "answer key"), request.answer(), request.maxScore());
    }
}
