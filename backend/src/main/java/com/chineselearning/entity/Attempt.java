package com.chineselearning.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class Attempt {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID guestSessionId;
    private String mode;
    private String status;
    @JdbcTypeCode(SqlTypes.JSON)
    private String configSnapshot;
    private Instant startedAt;
    private Instant lastActiveAt;
    private BigDecimal maxScore;

    protected Attempt() {
    }

    public Attempt(UUID guestSessionId, String mode, String configSnapshot, int questionCount, Instant now) {
        this.guestSessionId = guestSessionId;
        this.mode = mode;
        this.status = "IN_PROGRESS";
        this.configSnapshot = configSnapshot;
        this.startedAt = now;
        this.lastActiveAt = now;
        this.maxScore = BigDecimal.valueOf(questionCount);
    }

    public UUID getId() { return id; }
    public String getStatus() { return status; }
}
