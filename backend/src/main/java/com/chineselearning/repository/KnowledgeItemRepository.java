package com.chineselearning.repository;

import java.util.List;
import java.util.UUID;
import com.chineselearning.entity.KnowledgeItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KnowledgeItemRepository extends JpaRepository<KnowledgeItem, UUID> {
    @Query(value = """
        SELECT count(*) FROM knowledge_item item
        WHERE item.id = ANY(CAST(:itemIds AS uuid[])) AND item.active
          AND EXISTS (
              SELECT 1 FROM lesson_item link JOIN public_lesson lesson ON lesson.id = link.lesson_id
              WHERE link.item_id = item.id
                AND (cardinality(CAST(:levelIds AS uuid[])) = 0 OR lesson.level_id = ANY(CAST(:levelIds AS uuid[])))
                AND (cardinality(CAST(:lessonIds AS uuid[])) = 0 OR lesson.id = ANY(CAST(:lessonIds AS uuid[])))
          )
        """, nativeQuery = true)
    long countPracticeItems(@Param("itemIds") UUID[] itemIds, @Param("levelIds") UUID[] levelIds,
                            @Param("lessonIds") UUID[] lessonIds);

    @Query(value = """
        SELECT item.*
        FROM lesson_item link
        JOIN knowledge_item item ON item.id = link.item_id
        WHERE link.lesson_id = :lessonId
          AND item.active
          AND item.kind = :kind
          AND (:keyword = ''
               OR strpos(item.hanzi, :keyword) > 0
               OR strpos(lower(item.grammar_pattern), :keyword) > 0
               OR strpos(
                    lower(regexp_replace(translate(normalize(item.pinyin, NFD), 'Đđ', 'Dd'), '[\u0300-\u036f]', '', 'g')),
                    :keyword) > 0
               OR strpos(
                    lower(regexp_replace(translate(normalize(item.meaning_vi, NFD), 'Đđ', 'Dd'), '[\u0300-\u036f]', '', 'g')),
                    :keyword) > 0)
        ORDER BY coalesce(item.hanzi, item.grammar_pattern), item.id
        """, nativeQuery = true)
    List<KnowledgeItem> findPublicItems(@Param("lessonId") UUID lessonId, @Param("keyword") String keyword,
                                        @Param("kind") String kind);
}
