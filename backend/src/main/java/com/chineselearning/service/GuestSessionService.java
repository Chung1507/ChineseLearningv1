package com.chineselearning.service;

import java.util.Optional;
import java.util.UUID;

public interface GuestSessionService {

    String initialize(String token);

    // Resolve and record activity without creating a guest on protected routes.
    Optional<UUID> resolveCurrentGuestId(String token);
}
