package com.chineselearning.controller;

import java.time.Duration;

import com.chineselearning.dto.response.GuestSessionResponse;
import com.chineselearning.service.GuestSessionService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GuestSessionController {

    public static final String COOKIE_NAME = "CL_GUEST";

    private final GuestSessionService sessionService;
    private final Duration idleTimeout;
    private final boolean secureCookie;

    public GuestSessionController(
        GuestSessionService sessionService,
        @Value("${app.guest-session.idle-timeout}") Duration idleTimeout,
        @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookie
    ) {
        this.sessionService = sessionService;
        this.idleTimeout = idleTimeout;
        this.secureCookie = secureCookie;
    }

    @GetMapping("/api/v1/session")
    public ResponseEntity<GuestSessionResponse> initialize(
        @CookieValue(name = COOKIE_NAME, required = false) String token,
        CsrfToken csrf,
        HttpServletResponse response
    ) {
        String activeToken = sessionService.initialize(token);
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, activeToken)
            .httpOnly(true)
            .sameSite("Lax")
            .secure(secureCookie)
            .path("/")
            .maxAge(idleTimeout)
            .build();

        var body = new GuestSessionResponse(csrf.getHeaderName(), csrf.getToken());
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(body);
    }
}
