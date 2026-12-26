package com.chineselearning.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class StimulusRepository {
    public record Stimulus(UUID id, String kind, String textContent) {}
    private final JdbcClient db;

    public StimulusRepository(JdbcClient db) { this.db = db; }

    public Optional<Stimulus> find(UUID id) {
        if (id == null) return Optional.empty();
        return db.sql("SELECT id, kind, text_content FROM stimulus_version WHERE id = ?")
            .param(id).query(Stimulus.class).optional();
    }
}
