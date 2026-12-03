package com.chineselearning.repository;

import java.util.List;
import java.util.UUID;
import com.chineselearning.entity.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonRepository extends JpaRepository<Lesson, UUID> {
    List<Lesson> findByLevelIdOrderByLessonNoAsc(UUID levelId);
}
