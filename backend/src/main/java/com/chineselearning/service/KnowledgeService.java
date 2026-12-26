package com.chineselearning.service;

import java.util.List;
import java.util.UUID;
import com.chineselearning.dto.response.HskLevelResponse;
import com.chineselearning.dto.response.KnowledgeItemResponse;
import com.chineselearning.dto.response.LessonResponse;

public interface KnowledgeService {
    List<HskLevelResponse> listLevels();
    List<LessonResponse> listLessons(UUID levelId);
    LessonResponse getLesson(UUID lessonId);
    List<KnowledgeItemResponse> listItems(UUID lessonId, String keyword, String kind);
}
