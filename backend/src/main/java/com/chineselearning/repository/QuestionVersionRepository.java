package com.chineselearning.repository;

import java.util.List;
import java.util.UUID;

import com.chineselearning.entity.QuestionVersion;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface QuestionVersionRepository extends Repository<QuestionVersion, UUID> {
    java.util.Optional<QuestionVersion> findById(UUID id);
    List<QuestionVersion> findAllById(Iterable<UUID> ids);

    interface ContextLabels {
        UUID getVersionId();
        String getLabels();
    }

    @Query(value = """
        SELECT version.id AS "versionId", CAST(jsonb_build_object(
            'lessons', COALESCE((
                SELECT jsonb_agg(jsonb_build_object('id', lesson.id, 'title', lesson.title,
                    'levelName', level.name) ORDER BY level.level_no, lesson.lesson_no)
                FROM question_lesson link JOIN lesson ON lesson.id = link.lesson_id
                JOIN hsk_level level ON level.id = lesson.level_id
                WHERE link.question_version_id = version.id
            ), CAST('[]' AS jsonb)),
            'items', COALESCE((
                SELECT jsonb_agg(jsonb_build_object('id', item.id, 'hanzi', coalesce(item.hanzi, item.grammar_pattern),
                    'pinyin', item.pinyin, 'meaningVi', item.meaning_vi) ORDER BY item.id)
                FROM question_item link JOIN knowledge_item item ON item.id = link.item_id
                WHERE link.question_version_id = version.id
            ), CAST('[]' AS jsonb))
        ) AS text) AS labels
        FROM question_version version
        WHERE version.id = ANY(CAST(:versionIds AS uuid[]))
        """, nativeQuery = true)
    List<ContextLabels> findContextLabels(@Param("versionIds") UUID[] versionIds);

    @Query(value = """
        SELECT DISTINCT ON (version.question_id) version.*
        FROM question_version version
        WHERE version.review_status = 'APPROVED'
          AND (cardinality(CAST(:skills AS text[])) = 0 OR version.skill = ANY(CAST(:skills AS text[])))
          AND (cardinality(CAST(:questionIds AS uuid[])) = 0
               OR version.question_id = ANY(CAST(:questionIds AS uuid[])))
          AND version.type = ANY(CAST(:types AS text[]))
          AND EXISTS (
              SELECT 1
              FROM question_lesson link
              JOIN lesson ON lesson.id = link.lesson_id
              JOIN hsk_level level ON level.id = lesson.level_id
              JOIN release_question membership ON membership.question_version_id = link.question_version_id
              JOIN content_release release ON release.id = membership.release_id
              WHERE link.question_version_id = version.id
                AND release.status = 'ACTIVE'
                AND release.scope_key = concat('HSK', level.level_no, ':', version.skill)
                AND (cardinality(CAST(:levelIds AS uuid[])) = 0 OR level.id = ANY(CAST(:levelIds AS uuid[])))
                AND (cardinality(CAST(:lessonIds AS uuid[])) = 0 OR lesson.id = ANY(CAST(:lessonIds AS uuid[])))
                AND (cardinality(CAST(:itemIds AS uuid[])) = 0 OR EXISTS (
                    SELECT 1
                    FROM question_item relation
                    JOIN knowledge_item item ON item.id = relation.item_id
                    JOIN lesson_item assigned ON assigned.item_id = item.id AND assigned.lesson_id = lesson.id
                    WHERE relation.question_version_id = version.id AND item.active
                      AND item.id = ANY(CAST(:itemIds AS uuid[]))
                ))
          )
        ORDER BY version.question_id, version.version_no DESC
        """, nativeQuery = true)
    List<QuestionVersion> findPublished(
        @Param("levelIds") UUID[] levelIds,
        @Param("lessonIds") UUID[] lessonIds,
        @Param("itemIds") UUID[] itemIds,
        @Param("types") String[] types,
        @Param("skills") String[] skills,
        @Param("questionIds") UUID[] questionIds
    );
}
