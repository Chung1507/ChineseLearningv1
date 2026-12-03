package com.chineselearning.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "guest_session")
public class GuestSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, updatable = false, columnDefinition = "text")
    private String tokenHash;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant lastActiveAt;

    protected GuestSession() {
    }

    public GuestSession(String tokenHash, Instant now) {
        this.tokenHash = tokenHash;
        this.createdAt = now;
        this.lastActiveAt = now;
    }

    public UUID getId() {
        return id;
    }

    public boolean isActiveAfter(Instant cutoff) {
        return lastActiveAt.isAfter(cutoff);
    }

    public void recordActivity(Instant now) {
        lastActiveAt = now;
    }
}
