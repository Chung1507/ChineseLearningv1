package com.chineselearning.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RetentionJob {
    private final JdbcClient db;
    private final SystemSettings settings;
    private final AttemptService attempts;

    public record Result(int guests, int attempts, int audits) {}

    public RetentionJob(JdbcClient db, SystemSettings settings, AttemptService attempts) {
        this.db = db;
        this.settings = settings;
        this.attempts = attempts;
    }

    @Scheduled(initialDelayString = "${app.retention.interval-ms:60000}", fixedDelayString = "${app.retention.interval-ms:60000}")
    @Transactional
    public void run() { clean(OffsetDateTime.now(ZoneOffset.UTC)); }

    @Transactional
    public Result clean(OffsetDateTime now) {
        if (!db.sql("SELECT pg_try_advisory_xact_lock(713540052601)").query(Boolean.class).single()) return new Result(0, 0, 0);
        var policy = settings.read(false).policy();
        var inactive = now.minusDays(policy.inactiveDays());
        var completed = now.minusDays(policy.completedDays());
        var cancelled = now.minusDays(policy.cancelledDays());
        var guestCutoff = now.minusDays(policy.guestDays());
        int deleted = 0;
        var userIds = db.sql("""
            SELECT u.id FROM app_user u WHERE EXISTS (
              SELECT 1 FROM attempt a WHERE a.user_id=u.id AND (
                (a.status='IN_PROGRESS' AND ((a.expires_at IS NULL AND a.last_active_at <= ?) OR a.expires_at <= ?))
                OR (a.status IN ('SUBMITTED','EXPIRED') AND a.finished_at <= ?)
                OR (a.status='CANCELLED' AND a.finished_at <= ?)))
            ORDER BY u.id LIMIT 100 FOR UPDATE OF u SKIP LOCKED
            """).param(inactive).param(now).param(completed).param(cancelled).query(UUID.class).list();
        for (var id : userIds) {
            attempts.expireScheduled(id, true);
            deleted += db.sql("""
                DELETE FROM attempt WHERE user_id=? AND (
                   (status='IN_PROGRESS' AND last_active_at <= ? AND expires_at IS NULL)
                   OR (status IN ('SUBMITTED','EXPIRED') AND finished_at <= ?)
                   OR (status='CANCELLED' AND finished_at <= ?))
                """).param(id).param(inactive).param(completed).param(cancelled).update();
        }

        var expiredGuests = db.sql("""
            SELECT id FROM guest_session WHERE last_active_at <= ?
            ORDER BY last_active_at,id LIMIT 100 FOR UPDATE SKIP LOCKED
            """).param(guestCutoff).query(UUID.class).list();
        for (var id : expiredGuests) {
            deleted += db.sql("DELETE FROM attempt WHERE guest_session_id=?").param(id).update();
            db.sql("DELETE FROM guest_session WHERE id=?").param(id).update();
        }
        var dueGuests = db.sql("""
            SELECT g.id FROM guest_session g WHERE g.last_active_at > ? AND EXISTS (
                SELECT 1 FROM attempt a WHERE a.guest_session_id=g.id AND a.status='IN_PROGRESS' AND a.expires_at <= ?)
            ORDER BY g.id LIMIT 100 FOR UPDATE OF g SKIP LOCKED
            """).param(guestCutoff).param(now).query(UUID.class).list();
        for (var id : dueGuests) attempts.expireScheduled(id, false);

        int audits = db.sql("""
            DELETE FROM audit_event WHERE id IN
            (SELECT id FROM audit_event WHERE created_at <= ? ORDER BY created_at,id LIMIT 1000)
            """).param(now.minusDays(365)).update();
        return new Result(expiredGuests.size(), deleted, audits);
    }
}
