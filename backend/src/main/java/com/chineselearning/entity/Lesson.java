package com.chineselearning.entity;

import java.util.UUID;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Lesson {
    @Id
    private UUID id;
    private UUID levelId;
    private int lessonNo;
    private String title;

    protected Lesson() {
    }

    public UUID getId() { return id; }
    public UUID getLevelId() { return levelId; }
    public int getLessonNo() { return lessonNo; }
    public String getTitle() { return title; }
}
