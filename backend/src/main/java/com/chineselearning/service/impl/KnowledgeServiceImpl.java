package com.chineselearning.service.impl;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import com.chineselearning.dto.response.HskLevelResponse;
import com.chineselearning.dto.response.KnowledgeItemResponse;
import com.chineselearning.dto.response.LessonResponse;
import com.chineselearning.mapper.KnowledgeMapper;
import com.chineselearning.repository.HskLevelRepository;
import com.chineselearning.repository.KnowledgeItemRepository;
import com.chineselearning.repository.LessonRepository;
import com.chineselearning.service.KnowledgeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

@Service
@Transactional(readOnly = true)
public class KnowledgeServiceImpl implements KnowledgeService {
    private static final Pattern ACCENTS = Pattern.compile("[\\u0300-\\u036f]");
    private final HskLevelRepository levels;
    private final LessonRepository lessons;
    private final KnowledgeItemRepository items;

    public KnowledgeServiceImpl(HskLevelRepository levels, LessonRepository lessons, KnowledgeItemRepository items) {
        this.levels = levels;
        this.lessons = lessons;
        this.items = items;
    }

    @Override
    public List<HskLevelResponse> listLevels() {
        return levels.findAllByOrderByLevelNoAsc().stream().map(KnowledgeMapper::toResponse).toList();
    }

    @Override
    public List<LessonResponse> listLessons(UUID levelId) {
        if (!levels.existsById(levelId)) {
            throw notFound("LEVEL_NOT_FOUND", "Không tìm thấy cấp độ HSK.");
        }
        return lessons.findByLevelIdOrderByLessonNoAsc(levelId).stream().map(KnowledgeMapper::toResponse).toList();
    }

    @Override
    public LessonResponse getLesson(UUID lessonId) {
        return lessons.findPublicById(lessonId).map(KnowledgeMapper::toResponse)
            .orElseThrow(() -> notFound("LESSON_NOT_FOUND", "Không tìm thấy bài học."));
    }

    @Override
    public List<KnowledgeItemResponse> listItems(UUID lessonId, String keyword, String kind) {
        if (!List.of("VOCABULARY", "GRAMMAR").contains(kind)) {
            var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Nhóm kiến thức không hợp lệ.");
            throw new ErrorResponseException(HttpStatus.BAD_REQUEST, problem, null);
        }
        if (lessons.findPublicById(lessonId).isEmpty()) {
            throw notFound("LESSON_NOT_FOUND", "Không tìm thấy bài học.");
        }

        String decomposed = Normalizer.normalize(keyword.strip(), Normalizer.Form.NFD);
        String search = ACCENTS.matcher(decomposed.toLowerCase(Locale.ROOT)).replaceAll("").replace('đ', 'd');
        if (!keyword.isBlank() && search.isEmpty()) {
            return List.of();
        }

        return items.findPublicItems(lessonId, search, kind).stream().map(KnowledgeMapper::toResponse).toList();
    }

    private static ErrorResponseException notFound(String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, detail);
        problem.setProperty("code", code);
        return new ErrorResponseException(HttpStatus.NOT_FOUND, problem, null);
    }
}
