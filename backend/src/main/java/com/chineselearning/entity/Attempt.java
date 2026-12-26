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
    private UUID userId;
    private Instant expiresAt;
    private String mode;
    private String status;
    @JdbcTypeCode(SqlTypes.JSON)
    private String configSnapshot;
    private Instant startedAt;
    private Instant lastActiveAt;
    private Instant finishedAt;
    private BigDecimal earnedScore;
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

    public void claim(UUID ownerId) {
        userId = ownerId;
        guestSessionId = null;
    }

    public void setDeadline(Instant deadline) {
        expiresAt = deadline;
    }

    public Instant getExpiresAt() { return expiresAt; }
    public boolean hasResult() { return "SUBMITTED".equals(status) || "EXPIRED".equals(status); }

    public UUID getId() { return id; }
    public String getStatus() { return status; }
    public String getMode() { return mode; }
    public Instant getStartedAt() { return startedAt; }
    public String getConfigSnapshot() { return configSnapshot; }
    public Instant getFinishedAt() { return finishedAt; }
    public BigDecimal getEarnedScore() { return earnedScore; }
    public BigDecimal getMaxScore() { return maxScore; }

    public void touch(Instant now) {
        lastActiveAt = now;
    }

    public void saveProgress(String snapshot, Instant now) {
        configSnapshot = snapshot;
        touch(now);
    }

    public void submit(BigDecimal score, BigDecimal maximum, Instant now) {
        status = "SUBMITTED";
        earnedScore = score;
        maxScore = maximum;
        finishedAt = now;
        touch(now);
    }

    public void expire(BigDecimal score, BigDecimal maximum) {
        submit(score, maximum, expiresAt);
        status = "EXPIRED";
    }

    public void cancel(Instant now) {
        status = "CANCELLED";
        finishedAt = now;
        touch(now);
    }
}
