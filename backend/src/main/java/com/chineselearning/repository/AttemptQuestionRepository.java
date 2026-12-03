package com.chineselearning.repository;

import java.util.UUID;

import com.chineselearning.entity.AttemptQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptQuestionRepository extends JpaRepository<AttemptQuestion, UUID> {
}
