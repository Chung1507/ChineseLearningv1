package com.chineselearning.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.chineselearning.grading.GradingResult;
import com.chineselearning.grading.GradingStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class AttemptAnswer {
    @Id
    private UUID attemptQuestionId;
    @JdbcTypeCode(SqlTypes.JSON)
    private String answerData;
    private int revision;
    private Instant savedAt;
    private Instant confirmedAt;
    private BigDecimal earnedScore;
    @Enumerated(EnumType.STRING)
    private GradingStatus gradingStatus;

    protected AttemptAnswer() {
    }

    public AttemptAnswer(UUID questionId) {
        this.attemptQuestionId = questionId;
    }

    public void save(String data, Instant now) {
        answerData = data;
        savedAt = now;
        revision++;
    }

    public void confirm(GradingResult result, Instant now) {
        earnedScore = result.earnedScore().setScale(4);
        gradingStatus = result.status();
        confirmedAt = now;
    }

    public UUID getAttemptQuestionId() { return attemptQuestionId; }
    public String getAnswerData() { return answerData; }
    public Instant getSavedAt() { return savedAt; }
    public int getRevision() { return revision; }
    public boolean isConfirmed() { return confirmedAt != null; }
    public BigDecimal getEarnedScore() { return earnedScore; }
    public GradingStatus getGradingStatus() { return gradingStatus; }
}
