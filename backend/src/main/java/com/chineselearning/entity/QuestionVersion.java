package com.chineselearning.entity;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Immutable
@Table(name = "question_version")
public class QuestionVersion {
    @Id
    private UUID id;
    private UUID questionId;
    private UUID stimulusVersionId;
    private int versionNo;
    private int schemaVersion;
    private String skill;
    private String explanation;

    @Enumerated(EnumType.STRING)
    private QuestionType type;

    @JdbcTypeCode(SqlTypes.JSON)
    private String prompt;

    @JdbcTypeCode(SqlTypes.JSON)
    private String answerKey;

    protected QuestionVersion() {
    }

    public UUID getId() { return id; }
    public UUID getStimulusVersionId() { return stimulusVersionId; }
    public UUID getQuestionId() { return questionId; }
    public int getVersionNo() { return versionNo; }
    public int getSchemaVersion() { return schemaVersion; }
    public String getSkill() { return skill; }
    public QuestionType getType() { return type; }
    public String getPrompt() { return prompt; }
    public String getAnswerKey() { return answerKey; }
    public String getExplanation() { return explanation; }
}
