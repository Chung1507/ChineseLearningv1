package com.chineselearning.service;

import java.time.Duration;
import java.util.UUID;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class SystemSettings {
    public record Policy(@Min(1) @Max(10) int activeAttemptLimit, @Min(1) @Max(200) int maxQuestions,
                         @Min(1) @Max(180) int maxTestMinutes, @Min(1) @Max(5) int testAudioPlays,
                         @Min(1) @Max(30) int guestDays, @Min(1) @Max(365) int inactiveDays,
                         @Min(1) @Max(730) int completedDays, @Min(1) @Max(90) int cancelledDays) {}
    public record Snapshot(int revision, Policy policy) {}

    private final JdbcClient db;
    private final ObjectMapper json;
    private final Policy defaults;

    public SystemSettings(JdbcClient db, ObjectMapper json, @Value("${app.attempt.active-limit:10}") int activeLimit,
                          @Value("${app.guest-session.idle-timeout:7d}") Duration guestLifetime) {
        this.db = db;
        this.json = json;
        this.defaults = new Policy(Math.clamp(activeLimit, 1, 10), 200, 180, 2,
            (int) Math.clamp(guestLifetime.toDays(), 1, 30), 30, 365, 7);
    }

    public Snapshot read(boolean lock) {
        return db.sql("SELECT revision, policy::text FROM system_setting WHERE id=1" + (lock ? " FOR UPDATE" : ""))
            .query((rs, row) -> new Snapshot(rs.getInt(1), rs.getString(2) == null
                ? defaults : json.readValue(rs.getString(2), Policy.class))).single();
    }

    public Snapshot replace(Snapshot before, Policy next, UUID admin) {
        if (before.policy().equals(next)) return before;
        db.sql("UPDATE system_setting SET policy=CAST(? AS jsonb), revision=revision+1 WHERE id=1")
            .param(json.writeValueAsString(next)).update();
        audit(admin, null, "SETTINGS_UPDATED", json.writeValueAsString(java.util.Map.of("before", before.policy(), "after", next)));
        return new Snapshot(before.revision() + 1, next);
    }

    public void audit(UUID actor, UUID target, String action, String metadata) {
        db.sql("INSERT INTO audit_event(actor_id,account_target_id,action,metadata) VALUES (?,?,?,CAST(? AS jsonb))")
            .param(actor).param(target).param(action).param(metadata).update();
    }
}
