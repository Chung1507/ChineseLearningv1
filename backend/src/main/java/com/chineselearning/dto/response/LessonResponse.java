package com.chineselearning.dto.response;

import java.util.UUID;

public record LessonResponse(UUID id, UUID levelId, int lessonNo, String title) {
}
