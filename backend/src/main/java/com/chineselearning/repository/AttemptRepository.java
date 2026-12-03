package com.chineselearning.repository;

import java.util.Optional;
import java.util.UUID;

import com.chineselearning.entity.Attempt;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptRepository extends JpaRepository<Attempt, UUID> {
    Optional<Attempt> findByGuestSessionIdAndStatus(UUID guestSessionId, String status);
    Optional<Attempt> findByIdAndGuestSessionId(UUID id, UUID guestSessionId);
}
