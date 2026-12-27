package com.chineselearning.controller;

import com.chineselearning.common.Accounts;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AccountController {
    private final Accounts accounts;
    private final ObjectProvider<ClientRegistrationRepository> registrations;

    AccountController(Accounts accounts, ObjectProvider<ClientRegistrationRepository> registrations) {
        this.accounts = accounts;
        this.registrations = registrations;
    }

    record Profile(String displayName, String email, String role) {}
    record Session(boolean googleEnabled, Profile user, boolean deletionVerified) {}

    @GetMapping("/api/v1/me")
    ResponseEntity<Session> me(jakarta.servlet.http.HttpServletRequest request) {
        var account = accounts.current(false);
        var profile = account.map(user ->
            new Profile(user.displayName(), user.email(), user.role())).orElse(null);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(new Session(registrations.getIfAvailable() != null, profile, account.map(user ->
                com.chineselearning.common.Reauthentication.granted(request.getSession(false), user, java.time.Instant.now()))
                .orElse(false)));
    }
}
