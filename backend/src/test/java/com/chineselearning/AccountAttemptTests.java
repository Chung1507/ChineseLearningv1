package com.chineselearning;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.chineselearning.common.Accounts;
import com.chineselearning.service.GuestSessionService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"app.google.client-id=example.apps.googleusercontent.com",
    "app.google.client-secret=test-only", "app.attempt.active-limit=2"})
class AccountAttemptTests {
    @Autowired private WebApplicationContext context;
    @Autowired private Accounts accounts;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GuestSessionService guests;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void googleRegistrationUsesIssuerAndSubjectAndPreservesDatabaseRole() throws Exception {
        var identity = identity("https://accounts.google.com", UUID.randomUUID().toString(), "first@example.test");
        var user = accounts.register(identity);
        var sameSubjectAnotherIssuer = accounts.register(identity("https://other.example.test",
            identity.getSubject(), identity.getEmail()));
        try {
            assertThat(user.role()).isEqualTo("USER");
            assertThat(sameSubjectAnotherIssuer.id()).isNotEqualTo(user.id());
            jdbc.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", user.id());
            var updated = accounts.register(identity(identity.getIssuer().toString(),
                identity.getSubject(), "updated@example.test"));
            assertThat(updated.id()).isEqualTo(user.id());
            assertThat(updated.email()).isEqualTo("updated@example.test");
            assertThat(updated.role()).isEqualTo("ADMIN");

            mvc.perform(get("/oauth2/authorization/google").header("Host", "127.0.0.1:5173"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("https://accounts.google.com/")));
            var session = authenticated(identity);
            mvc.perform(get("/api/v1/me").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
            mvc.perform(post("/api/v1/logout").session(session)).andExpect(status().isForbidden());
            assertThat(session.isInvalid()).isFalse();
            mvc.perform(post("/api/v1/logout").session(session).with(csrf())).andExpect(status().isNoContent());
            assertThat(session.isInvalid()).isTrue();

            var lockedSession = authenticated(identity);
            jdbc.update("UPDATE app_user SET status = 'LOCKED' WHERE id = ?", user.id());
            mvc.perform(get("/api/v1/attempts").session(lockedSession)).andExpect(status().isUnauthorized());
            assertThat(lockedSession.isInvalid()).isTrue();
        } finally {
            jdbc.update("DELETE FROM app_user WHERE id IN (?, ?)", user.id(), sameSubjectAnotherIssuer.id());
        }
    }

    @Test
    void claimKeepsDeadlineAndProgressAndEnforcesOwnershipAndActiveCap() throws Exception {
        var identity = identity("https://accounts.google.com", UUID.randomUUID().toString(), "claim@example.test");
        var otherIdentity = identity("https://accounts.google.com", UUID.randomUUID().toString(), "other@example.test");
        var user = accounts.register(identity);
        var other = accounts.register(otherIdentity);
        var firstSession = authenticated(identity);
        var secondSession = authenticated(identity);
        var otherSession = authenticated(otherIdentity);
        String guestToken = guests.initialize(null);
        UUID guest = guests.resolveCurrentGuestId(guestToken).orElseThrow();
        String anotherToken = guests.initialize(null);
        UUID anotherGuest = guests.resolveCurrentGuestId(anotherToken).orElseThrow();
        Cookie cookie = new Cookie("CL_GUEST", guestToken);
        UUID active = jdbc.queryForObject("""
            INSERT INTO attempt (guest_session_id, mode, config_snapshot, max_score, expires_at)
            VALUES (?, 'TEST', '{"currentPosition":2}', 1, now() + interval '5 minutes') RETURNING id
            """, UUID.class, guest);
        UUID completed = jdbc.queryForObject("""
            INSERT INTO attempt (guest_session_id, mode, status, config_snapshot, max_score)
            VALUES (?, 'PRACTICE', 'SUBMITTED', '{}', 1) RETURNING id
            """, UUID.class, guest);
        UUID bankQuestion = jdbc.queryForObject(
            "INSERT INTO question (external_id) VALUES (?) RETURNING id", UUID.class, "claim-test-" + UUID.randomUUID());
        UUID version = jdbc.queryForObject("""
            INSERT INTO question_version (question_id, version_no, skill, type, prompt, answer_key, explanation)
            VALUES (?, 1, 'VOCABULARY', 'HANZI_INPUT', '{"text":"Prompt"}', '{"text":"学生"}', 'Explanation')
            RETURNING id
            """, UUID.class, bankQuestion);
        UUID attemptQuestion = jdbc.queryForObject("""
            INSERT INTO attempt_question (attempt_id, question_version_id, position, max_score, context_snapshot)
            VALUES (?, ?, 2, 1, '{}') RETURNING id
            """, UUID.class, active, version);
        jdbc.update("""
            INSERT INTO attempt_answer (attempt_question_id, answer_data, revision)
            VALUES (?, '{"text":"学生"}', 2)
            """, attemptQuestion);
        UUID owned = createActive(user.id());
        UUID full = createActive(user.id());

        String claim = "/api/v1/attempts/" + active + "/claim";
        try {
            var deadline = jdbc.queryForObject("SELECT expires_at::text FROM attempt WHERE id = ?", String.class, active);
            mvc.perform(get("/api/v1/attempts/guest-active").session(firstSession).cookie(cookie))
                .andExpect(status().isOk()).andExpect(jsonPath("$").value(active.toString()));
            mvc.perform(post(claim).session(otherSession).cookie(new Cookie("CL_GUEST", anotherToken)).with(csrf()))
                .andExpect(status().isNotFound());
            mvc.perform(post("/api/v1/attempts/" + completed + "/claim").session(firstSession).cookie(cookie).with(csrf()))
                .andExpect(status().isConflict());
            mvc.perform(post(claim).session(firstSession).cookie(cookie).with(csrf())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACTIVE_ATTEMPT_LIMIT"));
            assertThat(jdbc.queryForObject("SELECT guest_session_id FROM attempt WHERE id = ?", UUID.class, active))
                .isEqualTo(guest);
            mvc.perform(post("/api/v1/attempts/" + full + "/cancel").session(firstSession).with(csrf()))
                .andExpect(status().isNoContent());
            mvc.perform(post(claim).session(firstSession).cookie(cookie).with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPosition").value(2));
            mvc.perform(post(claim).session(firstSession).cookie(cookie).with(csrf())).andExpect(status().isOk());
            assertThat(jdbc.queryForObject("SELECT expires_at::text FROM attempt WHERE id = ?", String.class, active))
                .isEqualTo(deadline);
            assertThat(jdbc.queryForObject("SELECT guest_session_id FROM attempt WHERE id = ?", UUID.class, active)).isNull();
            mvc.perform(get("/api/v1/attempts/" + active).session(secondSession)).andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPosition").value(2))
                .andExpect(jsonPath("$.questions[0].answer.text").value("学生"))
                .andExpect(jsonPath("$.questions[0].revision").value(2));
            mvc.perform(get("/api/v1/attempts/" + active).session(otherSession)).andExpect(status().isNotFound());
            mvc.perform(get("/api/v1/attempts/" + active).cookie(cookie)).andExpect(status().isNotFound());
            mvc.perform(get("/api/v1/attempts").param("status", "IN_PROGRESS").session(secondSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(2));
            mvc.perform(get("/api/v1/attempts").session(otherSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
        } finally {
            jdbc.update("DELETE FROM attempt WHERE id IN (?, ?, ?, ?)", active, completed, owned, full);
            jdbc.update("DELETE FROM question_version WHERE id = ?", version);
            jdbc.update("DELETE FROM question WHERE id = ?", bankQuestion);
            jdbc.update("DELETE FROM guest_session WHERE id IN (?, ?)", guest, anotherGuest);
            jdbc.update("DELETE FROM app_user WHERE id IN (?, ?)", user.id(), other.id());
        }
    }

    private UUID createActive(UUID owner) {
        return jdbc.queryForObject("""
            INSERT INTO attempt (user_id, mode, config_snapshot, max_score)
            VALUES (?, 'PRACTICE', '{}', 1) RETURNING id
            """, UUID.class, owner);
    }

    private static OidcUser identity(String issuer, String subject, String email) {
        var idToken = OidcIdToken.withTokenValue("integration-test-token").issuer(issuer).subject(subject)
            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
            .claim("email", email).claim("name", "Test learner").claim("role", "ADMIN").build();
        return new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")), idToken);
    }

    private MockHttpSession authenticated(OidcUser identity) {
        var stamped = new Accounts.SessionIdentity(identity, accounts.find(identity, false).orElseThrow());
        var auth = new OAuth2AuthenticationToken(stamped, identity.getAuthorities(), "google");
        var session = new MockHttpSession(context.getServletContext());
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl(auth));
        return session;
    }
}
