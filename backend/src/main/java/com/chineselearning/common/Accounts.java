package com.chineselearning.common;

import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

@Component
public class Accounts {
    public record Account(UUID id, String email, String displayName, String role, String status) {}

    private final JdbcClient db;

    public Accounts(JdbcClient db) {
        this.db = db;
    }

    public Account register(OidcUser identity) {
        return db.sql("""
            INSERT INTO app_user (issuer, google_sub, email, display_name)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (issuer, google_sub) DO UPDATE
                SET email = excluded.email, display_name = excluded.display_name
            RETURNING id, email, display_name, role, status
            """).param(identity.getIssuer().toString()).param(identity.getSubject())
            .param(identity.getEmail()).param(identity.getFullName()).query(Account.class).single();
    }

    public Optional<Account> current(boolean lock) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OidcUser identity)) {
            return Optional.empty();
        }
        return db.sql("""
            SELECT id, email, display_name, role, status FROM app_user WHERE issuer = ? AND google_sub = ?
            """ + (lock ? " FOR UPDATE" : ""))
            .param(identity.getIssuer().toString()).param(identity.getSubject()).query(Account.class).optional()
            .filter(user -> "ACTIVE".equals(user.status()));
    }

    void invalidateLockedSession(HttpServletRequest request) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof OidcUser && current(false).isEmpty()) {
            var session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            SecurityContextHolder.clearContext();
        }
    }
}
