package com.chineselearning.entity;

import java.util.UUID;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "hsk_level")
public class HskLevel {
    @Id
    private UUID id;
    private short levelNo;
    private String name;

    protected HskLevel() {
    }

    public UUID getId() { return id; }
    public short getLevelNo() { return levelNo; }
    public String getName() { return name; }
}
