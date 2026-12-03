package com.chineselearning.repository;

import java.util.List;
import java.util.UUID;
import com.chineselearning.entity.KnowledgeItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KnowledgeItemRepository extends JpaRepository<KnowledgeItem, UUID> {
    @Query(value = """
        SELECT item.id, item.hanzi, item.pinyin, item.meaning_vi
        FROM lesson_item link
        JOIN knowledge_item item ON item.id = link.item_id
        WHERE link.lesson_id = :lessonId
          AND item.active
          AND item.kind = 'VOCABULARY'
          AND (:keyword = ''
               OR strpos(item.hanzi, :keyword) > 0
               OR strpos(
                    lower(regexp_replace(translate(normalize(item.pinyin, NFD), 'Đđ', 'Dd'), '[\u0300-\u036f]', '', 'g')),
                    :keyword) > 0
               OR strpos(
                    lower(regexp_replace(translate(normalize(item.meaning_vi, NFD), 'Đđ', 'Dd'), '[\u0300-\u036f]', '', 'g')),
                    :keyword) > 0)
        ORDER BY item.hanzi, item.id
        """, nativeQuery = true)
    List<KnowledgeItem> findPublicVocabulary(@Param("lessonId") UUID lessonId, @Param("keyword") String keyword);
}
