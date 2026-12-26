package com.chineselearning.repository;

import java.util.List;
import java.util.UUID;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import com.chineselearning.entity.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonRepository extends JpaRepository<Lesson, UUID> {
    @Query(value = "SELECT * FROM public_lesson WHERE level_id = :levelId ORDER BY lesson_no, id", nativeQuery = true)
    List<Lesson> findByLevelIdOrderByLessonNoAsc(UUID levelId);

    @Query(value = "SELECT * FROM public_lesson WHERE id = :id", nativeQuery = true)
    Optional<Lesson> findPublicById(UUID id);

    @Query(value = "SELECT * FROM public_lesson WHERE id IN (:ids)", nativeQuery = true)
    List<Lesson> findAllPublicById(java.util.Collection<UUID> ids);
}
