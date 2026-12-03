package com.chineselearning.repository;

import java.util.UUID;

import com.chineselearning.entity.AttemptAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptAnswerRepository extends JpaRepository<AttemptAnswer, UUID> {
}
