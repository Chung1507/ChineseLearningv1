package com.chineselearning.controller;

import java.util.Map;
import java.util.UUID;

import com.chineselearning.service.AttemptService;
import com.chineselearning.service.ListeningAudio;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ListeningController {
    private final AttemptService attempts;
    private final ListeningAudio audio;
    private final JdbcClient db;
    private final tools.jackson.databind.ObjectMapper json;

    ListeningController(AttemptService attempts, ListeningAudio audio, JdbcClient db, tools.jackson.databind.ObjectMapper json) {
        this.attempts = attempts;
        this.audio = audio;
        this.db = db;
        this.json = json;
    }

    @PostMapping("/api/v1/attempts/{id}/audio/{stimulusId}/play")
    @Transactional
    ResponseEntity<?> play(@CookieValue(name = GuestSessionController.COOKIE_NAME, required = false) String token,
                           @PathVariable UUID id, @PathVariable UUID stimulusId) {
        var attempt = attempts.owned(token, id);
        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            return problem(HttpStatus.CONFLICT, "ATTEMPT_CLOSED", "Bài làm đã kết thúc.");
        }
        boolean linked = db.sql("""
            SELECT EXISTS (SELECT 1 FROM attempt_question aq
                JOIN question_version q ON q.id = aq.question_version_id
                WHERE aq.attempt_id = ? AND q.stimulus_version_id = ? AND q.skill = 'LISTENING')
            """).param(id).param(stimulusId).query(Boolean.class).single();
        var stimulus = linked ? audio.listening(stimulusId).orElse(null) : null;
        if (stimulus == null) return problem(HttpStatus.NOT_FOUND, "AUDIO_NOT_FOUND", "Không tìm thấy audio.");
        boolean test = "TEST".equals(attempt.getMode());
        int limit = Math.clamp(json.readTree(attempt.getConfigSnapshot()).path("rules").path("policy").path("testAudioPlays")
            .asInt(2), 1, 5);
        int played = test ? db.sql("SELECT played FROM attempt_audio_playback WHERE attempt_id = ? AND stimulus_id = ?")
            .param(id).param(stimulusId).query(Integer.class).optional().orElse(0) : 0;
        if (test && played >= limit) {
            return problem(HttpStatus.CONFLICT, "AUDIO_LIMIT", "Bạn đã dùng hết lượt nghe.");
        }
        var rendered = audio.render(stimulus);
        if (attempt.getExpiresAt() != null && !java.time.Instant.now().isBefore(attempt.getExpiresAt())) {
            attempts.owned(token, id);
            return problem(HttpStatus.CONFLICT, "ATTEMPT_CLOSED", "Bài làm đã kết thúc.");
        }
        if (rendered.isEmpty()) {
            if (!test) return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("browserText", stimulus.textContent()));
            return problem(HttpStatus.SERVICE_UNAVAILABLE, "AUDIO_UNAVAILABLE", "Audio chưa khả dụng. Bạn có thể bỏ qua câu này.");
        }
        var response = ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(MediaType.parseMediaType("audio/wav"));
        if (test) {
            var count = db.sql("""
                INSERT INTO attempt_audio_playback(attempt_id, stimulus_id, played) VALUES (?, ?, 1)
                ON CONFLICT (attempt_id, stimulus_id) DO UPDATE SET played = attempt_audio_playback.played + 1
                WHERE attempt_audio_playback.played < ?
                RETURNING played
                """).param(id).param(stimulusId).param(limit).query(Integer.class).optional();
            if (count.isEmpty()) return problem(HttpStatus.CONFLICT, "AUDIO_LIMIT", "Bạn đã dùng hết lượt nghe.");
            response.header("X-Audio-Plays-Remaining", String.valueOf(limit - count.get()));
        }
        attempt.touch(java.time.Instant.now());
        return response.body(rendered.get());
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String code, String detail) {
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("code", code);
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);
    }
}
