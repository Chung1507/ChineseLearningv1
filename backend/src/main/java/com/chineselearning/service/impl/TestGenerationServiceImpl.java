package com.chineselearning.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import com.chineselearning.dto.response.AttemptResponse.GroupAvailability;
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
    private com.chineselearning.service.ListeningAudio audio;

    public TestGenerationServiceImpl(HskLevelRepository levels, LessonRepository lessons,
                                     KnowledgeItemRepository items, QuestionBankService bank) {
        this.levels = levels;
        this.lessons = lessons;
        this.items = items;
        this.bank = bank;
    }

    @org.springframework.beans.factory.annotation.Autowired
    void setListeningAudio(com.chineselearning.service.ListeningAudio audio) { this.audio = audio; }

    @Override
    public Availability preview(PracticeConfiguration config) {
        return selection(config).availability();
    }

    @Override
    public List<QuestionResponse> generate(PracticeConfiguration config) {
        var selection = selection(config);
        var preview = selection.availability();
        if (!preview.sufficient()) {
            throw problem(HttpStatus.UNPROCESSABLE_CONTENT, "INSUFFICIENT_QUESTIONS",
                "Số câu khả dụng không đủ cho cấu hình đã chọn.",
                Map.of("availableCount", preview.availableCount(), "groups", preview.groups()));
        }
        var questions = new ArrayList<QuestionResponse>();
        for (var group : preview.groups()) {
            var options = new ArrayList<>(selection.candidates().get(group.skill()));
            Collections.shuffle(options);
            questions.addAll(options.subList(0, group.requestedCount()));
        }
        Collections.shuffle(questions);
        return List.copyOf(questions);
    }

    private record Selection(Availability availability, Map<String, List<QuestionResponse>> candidates) {}

    private Selection selection(PracticeConfiguration config) {
        if ("PRACTICE".equals(config.mode()) && config.durationMinutes() != null) {
            throw invalidConfiguration("Chỉ chế độ kiểm tra có giới hạn thời gian.");
        }
        var skills = config.skills().stream().sorted().toList();
        int total = config.questionCount();
        var allocation = config.allocation();
        if (total < skills.size() || (allocation != null && (!allocation.keySet().equals(config.skills())
                || allocation.values().stream().anyMatch(amount -> amount == null || amount < 1 || amount > 200)
                || allocation.values().stream().mapToInt(Integer::intValue).sum() != total))) {
            throw invalidConfiguration("Mỗi nhóm cần ít nhất một câu và tổng phân bổ phải bằng số câu đã chọn.");
        }
        var candidates = candidates(config).stream().filter(question -> !"LISTENING".equals(question.skill())
            || (audio != null && audio.available(question.stimulusId(),
                "PRACTICE".equals(config.mode()) && Boolean.TRUE.equals(config.browserMandarin()))))
            .collect(Collectors.groupingBy(QuestionResponse::skill));
        var groups = new ArrayList<GroupAvailability>();
        int availableCount = 0;
        for (int index = 0; index < skills.size(); index++) {
            String skill = skills.get(index);
            int requested = allocation == null ? total / skills.size() + (index < total % skills.size() ? 1 : 0)
                : allocation.get(skill);
            int available = candidates.getOrDefault(skill, List.of()).size();
            groups.add(new GroupAvailability(skill, requested, available));
            availableCount += available;
        }
        var availability = new Availability(availableCount,
            groups.stream().allMatch(group -> group.availableCount() >= group.requestedCount()), groups);
        return new Selection(availability, candidates);
    }

    private static ErrorResponseException invalidConfiguration(String detail) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_CONFIGURATION", detail, Map.of());
    }

    private List<QuestionResponse> candidates(PracticeConfiguration config) {
        var scope = config.scope();
        if (scope.levelIds().isEmpty() && scope.lessonIds().isEmpty() && scope.itemIds().isEmpty()) {
            throw invalidScope("Hãy chọn ít nhất một cấp độ, bài học hoặc từ vựng.");
        }
        if (levels.findAllById(scope.levelIds()).size() != scope.levelIds().size()) {
            throw invalidScope("Có cấp độ HSK không tồn tại.");
        }
        var selectedLessons = scope.lessonIds().isEmpty() ? List.<com.chineselearning.entity.Lesson>of() : lessons.findAllPublicById(scope.lessonIds());
        if (selectedLessons.size() != scope.lessonIds().size() || selectedLessons.stream()
            .anyMatch(lesson -> !scope.levelIds().isEmpty() && !scope.levelIds().contains(lesson.getLevelId()))) {
            throw invalidScope("Có bài học không tồn tại hoặc nằm ngoài cấp độ đã chọn.");
        }
        if (!scope.itemIds().isEmpty() && items.countPracticeItems(array(scope.itemIds()),
            array(scope.levelIds()), array(scope.lessonIds())) != scope.itemIds().size()) {
            throw invalidScope("Có từ vựng không khả dụng hoặc nằm ngoài cấp độ, bài học đã chọn.");
        }
        return config.skills().equals(Set.of("VOCABULARY"))
            ? bank.findPublishedVocabulary(scope.levelIds(), scope.lessonIds(), scope.itemIds())
            : bank.findPublishedForSkills(scope.levelIds(), scope.lessonIds(), scope.itemIds(), config.skills());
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
