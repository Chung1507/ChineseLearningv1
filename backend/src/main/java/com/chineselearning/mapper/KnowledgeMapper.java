package com.chineselearning.mapper;

import com.chineselearning.dto.response.HskLevelResponse;
import com.chineselearning.dto.response.KnowledgeItemResponse;
import com.chineselearning.dto.response.LessonResponse;
import com.chineselearning.entity.HskLevel;
import com.chineselearning.entity.KnowledgeItem;
import com.chineselearning.entity.Lesson;

public final class KnowledgeMapper {
    private KnowledgeMapper() {
    }

    public static HskLevelResponse toResponse(HskLevel level) {
        return new HskLevelResponse(level.getId(), level.getLevelNo(), level.getName());
    }

    public static LessonResponse toResponse(Lesson lesson) {
        return new LessonResponse(lesson.getId(), lesson.getLevelId(), lesson.getLessonNo(), lesson.getTitle());
    }

    public static KnowledgeItemResponse toResponse(KnowledgeItem item) {
        return new KnowledgeItemResponse(item.getId(), item.getHanzi(), item.getPinyin(), item.getMeaningVi(), item.getGrammarPattern());
    }
}
