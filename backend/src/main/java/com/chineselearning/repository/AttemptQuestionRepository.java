package com.chineselearning.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.chineselearning.entity.AttemptQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttemptQuestionRepository extends JpaRepository<AttemptQuestion, UUID> {
    List<AttemptQuestion> findAllByAttemptIdOrderByPosition(UUID attemptId);
    Optional<AttemptQuestion> findByIdAndAttemptId(UUID id, UUID attemptId);
    boolean existsByAttemptIdAndPosition(UUID attemptId, int position);

    @Query(value = """
        SELECT level.name
        FROM hsk_level level
        WHERE EXISTS (
            SELECT 1
            FROM attempt_question row
            JOIN attempt a ON a.id = row.attempt_id
            JOIN question_lesson link ON link.question_version_id = row.question_version_id
            JOIN lesson ON lesson.id = link.lesson_id AND lesson.level_id = level.id
            WHERE row.attempt_id = :attemptId
              AND (COALESCE(jsonb_array_length(a.config_snapshot #> '{scope,levelIds}'), 0) = 0
                   OR jsonb_exists(a.config_snapshot #> '{scope,levelIds}', CAST(level.id AS text)))
              AND (COALESCE(jsonb_array_length(a.config_snapshot #> '{scope,lessonIds}'), 0) = 0
                   OR jsonb_exists(a.config_snapshot #> '{scope,lessonIds}', CAST(lesson.id AS text)))
              AND (COALESCE(jsonb_array_length(a.config_snapshot #> '{scope,itemIds}'), 0) = 0 OR EXISTS (
                  SELECT 1 FROM question_item item
                  JOIN lesson_item assigned ON assigned.item_id = item.item_id AND assigned.lesson_id = lesson.id
                  WHERE item.question_version_id = row.question_version_id
                    AND jsonb_exists(a.config_snapshot #> '{scope,itemIds}', CAST(item.item_id AS text))
              ))
        )
        ORDER BY level.level_no
        """, nativeQuery = true)
    List<String> findLevelNames(@Param("attemptId") UUID attemptId);
}
