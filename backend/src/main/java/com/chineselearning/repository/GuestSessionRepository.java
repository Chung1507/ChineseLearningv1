package com.chineselearning.repository;

import java.util.Optional;
import java.util.UUID;

import com.chineselearning.entity.GuestSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface GuestSessionRepository extends JpaRepository<GuestSession, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<GuestSession> findByTokenHash(String tokenHash);
}
