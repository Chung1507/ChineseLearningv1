package com.chineselearning.entity;

import java.util.UUID;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class KnowledgeItem {
    @Id
    private UUID id;
    private String hanzi;
    private String pinyin;
    private String meaningVi;

    protected KnowledgeItem() {
    }

    public UUID getId() { return id; }
    public String getHanzi() { return hanzi; }
    public String getPinyin() { return pinyin; }
    public String getMeaningVi() { return meaningVi; }
}
