package com.chineselearning.repository;

import java.util.Optional;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import java.util.UUID;

import com.chineselearning.entity.Attempt;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptRepository extends JpaRepository<Attempt, UUID> {
    Optional<Attempt> findByGuestSessionIdAndStatus(UUID guestSessionId, String status);
    List<Attempt> findAllByUserIdAndStatusOrderByStartedAtDescIdDesc(UUID userId, String status);
    Slice<Attempt> findAllByUserIdOrderByStartedAtDescIdDesc(UUID userId, Pageable pageable);
    Slice<Attempt> findAllByUserIdAndStatusOrderByStartedAtDescIdDesc(UUID userId, String status, Pageable pageable);
    Optional<Attempt> findByIdAndUserId(UUID id, UUID userId);

    Optional<Attempt> findByIdAndGuestSessionId(UUID id, UUID guestSessionId);
}
