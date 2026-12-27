package com.chineselearning.common;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import jakarta.servlet.http.HttpSession;

public final class Reauthentication {
    private static final String INTENT = Reauthentication.class.getName() + ".intent";
    private static final String GRANT = Reauthentication.class.getName() + ".grant";
    private record Proof(UUID account, long generation, Instant time) {}

    private Reauthentication() {}

    public static void clear(HttpSession session) {
        if (session != null) {
            session.removeAttribute(INTENT);
            session.removeAttribute(GRANT);
        }
    }

    public static void start(HttpSession session, Accounts.Account account, Instant now) {
        clear(session);
        session.setAttribute(INTENT, new Proof(account.id(), account.sessionGeneration(), now));
    }

    static boolean started(HttpSession session, Instant now) {
        return session != null && session.getAttribute(INTENT) instanceof Proof proof && validTime(proof, now);
    }

    public static boolean complete(HttpSession session, Accounts.Account account, Instant authenticatedAt, Instant now) {
        if (session == null) return false;
        Object pending = session.getAttribute(INTENT);
        clear(session);
        if (!(pending instanceof Proof proof) || !matches(proof, account, now)
            || authenticatedAt == null || authenticatedAt.isBefore(proof.time().truncatedTo(ChronoUnit.SECONDS))
            || authenticatedAt.isAfter(now.plusSeconds(10))) return false;
        session.setAttribute(GRANT, new Proof(account.id(), account.sessionGeneration(), now));
        return true;
    }

    public static boolean granted(HttpSession session, Accounts.Account account, Instant now) {
        return session != null && session.getAttribute(GRANT) instanceof Proof proof && matches(proof, account, now);
    }

    private static boolean matches(Proof proof, Accounts.Account account, Instant now) {
        return proof.account().equals(account.id()) && proof.generation() == account.sessionGeneration() && validTime(proof, now);
    }

    private static boolean validTime(Proof proof, Instant now) {
        return !now.isBefore(proof.time()) && now.isBefore(proof.time().plusSeconds(300));
    }
}
