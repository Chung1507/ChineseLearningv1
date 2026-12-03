package com.chineselearning.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.response.AttemptResponse.Availability;
import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.repository.HskLevelRepository;
import com.chineselearning.repository.KnowledgeItemRepository;
import com.chineselearning.repository.LessonRepository;
import com.chineselearning.service.QuestionBankService;
import com.chineselearning.service.TestGenerationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

@Service
@Transactional(readOnly = true)
public class TestGenerationServiceImpl implements TestGenerationService {
    private final HskLevelRepository levels;
    private final LessonRepository lessons;
    private final KnowledgeItemRepository items;
    private final QuestionBankService bank;

    public TestGenerationServiceImpl(HskLevelRepository levels, LessonRepository lessons,
                                     KnowledgeItemRepository items, QuestionBankService bank) {
        this.levels = levels;
        this.lessons = lessons;
        this.items = items;
        this.bank = bank;
    }

    @Override
    public Availability preview(PracticeConfiguration config) {
        int count = candidates(config).size();
        return new Availability(count, count >= config.questionCount());
    }

    @Override
    public List<QuestionResponse> generate(PracticeConfiguration config) {
        var candidates = new ArrayList<>(candidates(config));
        if (candidates.size() < config.questionCount()) {
            throw problem(HttpStatus.UNPROCESSABLE_CONTENT, "INSUFFICIENT_QUESTIONS",
                "Số câu khả dụng không đủ cho cấu hình đã chọn.", Map.of("availableCount", candidates.size()));
        }
        Collections.shuffle(candidates);
        return List.copyOf(candidates.subList(0, config.questionCount()));
    }

    private List<QuestionResponse> candidates(PracticeConfiguration config) {
        var scope = config.scope();
        if (scope.levelIds().isEmpty() && scope.lessonIds().isEmpty() && scope.itemIds().isEmpty()) {
            throw invalidScope("Hãy chọn ít nhất một cấp độ, bài học hoặc từ vựng.");
        }
        if (levels.findAllById(scope.levelIds()).size() != scope.levelIds().size()) {
            throw invalidScope("Có cấp độ HSK không tồn tại.");
        }
        var selectedLessons = lessons.findAllById(scope.lessonIds());
        if (selectedLessons.size() != scope.lessonIds().size() || selectedLessons.stream()
            .anyMatch(lesson -> !scope.levelIds().isEmpty() && !scope.levelIds().contains(lesson.getLevelId()))) {
            throw invalidScope("Có bài học không tồn tại hoặc nằm ngoài cấp độ đã chọn.");
        }
        if (!scope.itemIds().isEmpty() && items.countPracticeItems(array(scope.itemIds()),
            array(scope.levelIds()), array(scope.lessonIds())) != scope.itemIds().size()) {
            throw invalidScope("Có từ vựng không khả dụng hoặc nằm ngoài cấp độ, bài học đã chọn.");
        }
        return bank.findPublishedVocabulary(scope.levelIds(), scope.lessonIds(), scope.itemIds());
    }

    private static UUID[] array(Set<UUID> ids) {
        return ids.toArray(UUID[]::new);
    }

    private static ErrorResponseException invalidScope(String detail) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_SCOPE", detail, Map.of());
    }

    private static ErrorResponseException problem(HttpStatus status, String code, String detail, Map<String, ?> extras) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        extras.forEach(problem::setProperty);
        return new ErrorResponseException(status, problem, null);
    }
}
