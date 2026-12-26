package com.chineselearning.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class AttemptQuestion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID attemptId;
    private UUID questionVersionId;
    private int position;
    private boolean flagged;
    private BigDecimal maxScore;
    @JdbcTypeCode(SqlTypes.JSON)
    private String contextSnapshot;

    protected AttemptQuestion() {
    }

    public AttemptQuestion(UUID attemptId, UUID questionVersionId, int position, String contextSnapshot) {
        this.attemptId = attemptId;
        this.questionVersionId = questionVersionId;
        this.position = position;
        this.maxScore = BigDecimal.ONE;
        this.contextSnapshot = contextSnapshot;
    }

    public boolean isFlagged() { return flagged; }
    public void setFlagged(boolean flagged) { this.flagged = flagged; }

    public UUID getId() { return id; }
    public UUID getQuestionVersionId() { return questionVersionId; }
    public int getPosition() { return position; }
    public BigDecimal getMaxScore() { return maxScore; }
    public String getContextSnapshot() { return contextSnapshot; }
}
