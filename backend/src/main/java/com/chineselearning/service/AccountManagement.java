package com.chineselearning.service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.chineselearning.common.Accounts;
import com.chineselearning.common.Reauthentication;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

@Service
public class AccountManagement {
    public record User(UUID id, String email, String displayName, String role, String status, OffsetDateTime createdAt) {}
    public record UserPage(List<User> items, boolean hasNext) {}
    public record Audit(long id, String action, OffsetDateTime createdAt, String metadata) {}
    public record Login(long id, String email, String displayName, OffsetDateTime createdAt) {}
    public record LoginPage(List<Login> items, boolean hasNext) {}

    private final JdbcClient db;
    private final Accounts accounts;
    private final SystemSettings settings;
    public AccountManagement(JdbcClient db, Accounts accounts, SystemSettings settings) {
        this.db = db;
        this.accounts = accounts;
        this.settings = settings;
    }

    public UserPage users(String query, int page) {
        requireAdmin(false);
        if (query.length() > 120 || page < 0 || page > 10000) {
            throw problem(HttpStatus.BAD_REQUEST, "INVALID_USER_QUERY", "Bộ lọc tài khoản không hợp lệ.");
        }
        var rows = db.sql("""
            SELECT id,email,display_name,role,status,created_at FROM app_user
            WHERE strpos(lower(coalesce(email,'')),lower(?)) > 0
               OR strpos(lower(coalesce(display_name,'')),lower(?)) > 0
            ORDER BY created_at DESC,id DESC LIMIT 21 OFFSET ?
            """).param(query.strip()).param(query.strip()).param(page * 20).query(User.class).list();
        return new UserPage(rows.stream().limit(20).toList(), rows.size() > 20);
    }

    @Transactional
    public User action(UUID id, String action) {
        settings.read(true);
        var admin = requireAdmin(true);
        var target = user(id);
        switch (action == null ? "" : action) {
            case "LOCK" -> {
                if ("LOCKED".equals(target.status())) return target;
                if (id.equals(admin.id())) throw problem(HttpStatus.CONFLICT, "SELF_LOCK", "Không thể tự khóa tài khoản.");
                protectLastAdmin(target.role(), target.status());
                setStatus(id, "LOCKED");
            }
            case "UNLOCK" -> {
                if ("ACTIVE".equals(target.status())) return target;
                setStatus(id, "ACTIVE");
            }
            case "REVOKE" -> db.sql("UPDATE app_user SET session_generation=session_generation+1 WHERE id=?").param(id).update();
            default -> throw problem(HttpStatus.BAD_REQUEST, "INVALID_USER_ACTION", "Thao tác tài khoản không hợp lệ.");
        }
        settings.audit(admin.id(), id, "USER_" + action, "{}");
        return user(id);
    }

    public List<Audit> settingsAudit() {
        requireAdmin(false);
        return db.sql("""
            SELECT id,action,created_at,metadata::text FROM audit_event
            WHERE action='SETTINGS_UPDATED' ORDER BY id DESC LIMIT 25
            """).query(Audit.class).list();
    }

    public LoginPage logins(String query, int page) {
        requireAdmin(false);
        if (query.length() > 120 || page < 0 || page > 10000) {
            throw problem(HttpStatus.BAD_REQUEST, "INVALID_LOGIN_QUERY", "Bộ lọc lịch sử đăng nhập không hợp lệ.");
        }
        var rows = db.sql("""
            SELECT event.id, account.email, account.display_name, event.created_at
            FROM audit_event event JOIN app_user account ON account.id = event.actor_id
            WHERE event.action = 'LOGIN_SUCCEEDED'
              AND (strpos(lower(coalesce(account.email, '')), lower(?)) > 0
                OR strpos(lower(coalesce(account.display_name, '')), lower(?)) > 0)
            ORDER BY event.created_at DESC, event.id DESC LIMIT 21 OFFSET ?
            """).param(query.strip()).param(query.strip()).param(page * 20).query(Login.class).list();
        return new LoginPage(rows.stream().limit(20).toList(), rows.size() > 20);
    }

    @Transactional
    public SystemSettings.Snapshot configure(int revision, SystemSettings.Policy policy) {
        var before = settings.read(true);
        var admin = requireAdmin(true);
        if (revision != before.revision()) throw problem(HttpStatus.CONFLICT, "SETTINGS_STALE", "Cấu hình đã thay đổi. Hãy tải lại.");
        return settings.replace(before, policy, admin.id());
    }

    @Transactional
    public void deleteAccount(HttpSession session, String confirmation) {
        settings.read(true);
        var owner = requireUser(true);
        checkConfirmation(confirmation, "DELETE_ACCOUNT");
        if (!Reauthentication.granted(session, owner, Instant.now())) {
            throw problem(HttpStatus.FORBIDDEN, "REAUTH_REQUIRED", "Cần xác thực lại bằng Google để xóa tài khoản.");
        }
        protectLastAdmin(owner.role(), owner.status());
        db.sql("DELETE FROM attempt WHERE user_id=?").param(owner.id()).update();
        db.sql("DELETE FROM app_user WHERE id=?").param(owner.id()).update();
        settings.audit(null, null, "ACCOUNT_DELETED", "{}");
    }

    public Accounts.Account requireUser(boolean lock) {
        return accounts.current(lock).orElseThrow(() -> problem(HttpStatus.UNAUTHORIZED, "LOGIN_REQUIRED", "Hãy đăng nhập."));
    }

    private Accounts.Account requireAdmin(boolean lock) {
        var user = requireUser(lock);
        if (!"ADMIN".equals(user.role())) throw problem(HttpStatus.FORBIDDEN, "ADMIN_REQUIRED", "Cần quyền quản trị.");
        return user;
    }

    private User user(UUID id) {
        return db.sql("SELECT id,email,display_name,role,status,created_at FROM app_user WHERE id=?")
            .param(id).query(User.class).optional().orElseThrow(() ->
                problem(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy tài khoản."));
    }

    private void setStatus(UUID id, String status) {
        db.sql("UPDATE app_user SET status=?, session_generation=session_generation+1 WHERE id=?")
            .param(status).param(id).update();
    }

    private void protectLastAdmin(String role, String status) {
        if ("ADMIN".equals(role) && "ACTIVE".equals(status)
            && db.sql("SELECT count(*) FROM app_user WHERE role='ADMIN' AND status='ACTIVE'").query(Long.class).single() <= 1) {
            throw problem(HttpStatus.CONFLICT, "LAST_ADMIN", "Cần giữ ít nhất một quản trị viên đang hoạt động.");
        }
    }

    private static void checkConfirmation(String supplied, String expected) {
        if (!expected.equals(supplied)) throw problem(HttpStatus.BAD_REQUEST, "CONFIRMATION_REQUIRED", "Cần xác nhận thao tác xóa.");
    }

    public static ErrorResponseException problem(HttpStatus status, String code, String detail) {
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("code", code);
        return new ErrorResponseException(status, body, null);
    }
}
