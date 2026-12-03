package com.chineselearning.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.chineselearning.entity.AttemptQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptQuestionRepository extends JpaRepository<AttemptQuestion, UUID> {
    List<AttemptQuestion> findAllByAttemptIdOrderByPosition(UUID attemptId);
    Optional<AttemptQuestion> findByIdAndAttemptId(UUID id, UUID attemptId);
    boolean existsByAttemptIdAndPosition(UUID attemptId, int position);
}
