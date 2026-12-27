package com.chineselearning.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.chineselearning.grading.GradingStatus;
import tools.jackson.databind.JsonNode;

public record ResultReport(
    UUID attemptId, String mode, String status, List<String> levelNames, List<String> knowledgeGroups,
    int questionCount, BigDecimal earnedScore, BigDecimal maxScore, BigDecimal scorePercentage,
    long correct, long incorrect, long partiallyCorrect, long unanswered,
    Instant startedAt, Instant finishedAt, long elapsedSeconds,
    List<Breakdown> bySkill, List<Breakdown> byType, List<Breakdown> byLesson, List<Breakdown> byItem,
    List<Recommendation> recommendations, List<Review> questions
) {
    public record Lesson(UUID id, String title, String levelName) {}
    public record Item(UUID id, String hanzi, String pinyin, String meaningVi) {}
    public record Breakdown(String id, String label, int questionCount, int gradedCount, BigDecimal earnedScore,
                            BigDecimal maxScore, BigDecimal scorePercentage) {}
    public record Recommendation(Item item, String reason) {}
    public record Review(UUID questionId, int position, QuestionResponse content, JsonNode userAnswer,
                         JsonNode correctAnswer, boolean confirmed, GradingStatus gradingStatus,
                         BigDecimal earnedScore, BigDecimal maxScore, String explanation,
                         List<Lesson> lessons, List<Item> items) {}
}
