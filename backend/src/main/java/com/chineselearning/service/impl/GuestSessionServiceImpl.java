package com.chineselearning.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import com.chineselearning.entity.GuestSession;
import com.chineselearning.repository.GuestSessionRepository;
import com.chineselearning.service.GuestSessionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GuestSessionServiceImpl implements GuestSessionService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern TOKEN_FORMAT = Pattern.compile("[A-Za-z0-9_-]{43}");

    private final GuestSessionRepository repository;
    private final Duration idleTimeout;

    public GuestSessionServiceImpl(
        GuestSessionRepository repository,
        @Value("${app.guest-session.idle-timeout}") Duration idleTimeout
    ) {
        if (idleTimeout.toSeconds() < 1) {
            throw new IllegalArgumentException("Guest idle timeout must be at least one second");
        }
        this.repository = repository;
        this.idleTimeout = idleTimeout;
    }

    @Override
    @Transactional
    public String initialize(String token) {
        if (findAndTouch(token).isPresent()) {
            return token;
        }

        byte[] entropy = new byte[32];
        RANDOM.nextBytes(entropy);
        String newToken = Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
        repository.save(new GuestSession(hash(newToken), Instant.now()));
        return newToken;
    }

    @Override
    @Transactional
    public Optional<UUID> resolveCurrentGuestId(String token) {
        return findAndTouch(token).map(GuestSession::getId);
    }

    private Optional<GuestSession> findAndTouch(String token) {
        if (token == null || !TOKEN_FORMAT.matcher(token).matches()) {
            return Optional.empty();
        }

        return repository.findByTokenHash(hash(token)).filter(session -> {
            Instant now = Instant.now();
            if (!session.isActiveAfter(now.minus(idleTimeout))) {
                return false;
            }
            session.recordActivity(now);
            return true;
        });
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
