package com.chineselearning;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

import com.chineselearning.service.GuestSessionService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChineseLearningApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private GuestSessionService guestSessions;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void healthIsPublicAndDoesNotExposeComponentDetails() throws Exception {
        var response = get("/actuator/health");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(response.body(), "$.status")).isEqualTo("UP");
        assertThat(response.body()).doesNotContain("\"components\"", "\"details\"");
    }

    @Test
    void otherRoutesAreDeniedByDefault() throws Exception {
        assertThat(get("/api/v1/attempts").statusCode()).isEqualTo(403);
    }

    @Test
    void initializesAndReusesGuestSession() throws Exception {
        var initial = get("/api/v1/session");
        String token = guestToken(initial);
        UUID id = guestSessions.resolveCurrentGuestId(token).orElseThrow();

        assertThat(initial.headers().allValues("Set-Cookie"))
            .anySatisfy(cookie -> assertThat(cookie).startsWith("CL_GUEST=").contains("HttpOnly", "SameSite=Lax"))
            .anySatisfy(cookie -> assertThat(cookie).startsWith("JSESSIONID="));
        assertThat(initial.headers().firstValue("Cache-Control")).hasValue("no-store");
        assertThat(initial.body()).doesNotContain(token, id.toString());
        assertThat(JsonPath.<String>read(initial.body(), "$.csrfToken")).isNotBlank();
        assertThat(jdbc.queryForObject("select token_hash from guest_session where id = ?", String.class, id))
            .isEqualTo(hash(token));
        assertThat(guestToken(getSession(token))).isEqualTo(token);
        assertThat(guestSessions.resolveCurrentGuestId(token)).contains(id);
    }

    @Test
    void expiredGuestIsReplacedOnlyByInitialization() throws Exception {
        String expiredToken = guestToken(get("/api/v1/session"));
        UUID expiredId = guestSessions.resolveCurrentGuestId(expiredToken).orElseThrow();
        jdbc.update("update guest_session set last_active_at = now() - interval '10 days' where id = ?", expiredId);

        assertThat(guestSessions.resolveCurrentGuestId(expiredToken)).isEmpty();
        String replacement = guestToken(getSession(expiredToken));
        assertThat(replacement).isNotEqualTo(expiredToken);
        assertThat(guestSessions.resolveCurrentGuestId(replacement).orElseThrow()).isNotEqualTo(expiredId);
        assertThat(guestSessions.resolveCurrentGuestId(expiredToken)).isEmpty();
    }

    @Test
    void onlyTheOriginalCookieResolvesItsGuest() throws Exception {
        String original = guestToken(get("/api/v1/session"));
        UUID originalId = guestSessions.resolveCurrentGuestId(original).orElseThrow();
        String tampered = (original.startsWith("A") ? "B" : "A") + original.substring(1);

        assertThat(guestSessions.resolveCurrentGuestId(originalId.toString())).isEmpty();
        assertThat(guestSessions.resolveCurrentGuestId(hash(original))).isEmpty();
        assertThat(guestSessions.resolveCurrentGuestId(tampered)).isEmpty();
        String otherToken = guestToken(getSession(tampered));
        assertThat(guestSessions.resolveCurrentGuestId(otherToken).orElseThrow()).isNotEqualTo(originalId);
        assertThat(guestSessions.resolveCurrentGuestId(original)).contains(originalId);
    }

    private static String guestToken(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(200);
        return response.headers().allValues("Set-Cookie").stream()
            .filter(cookie -> cookie.startsWith("CL_GUEST="))
            .findFirst()
            .orElseThrow()
            .split(";", 2)[0]
            .substring("CL_GUEST=".length());
    }

    private static String hash(String token) throws Exception {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return send(request(path).build());
    }

    private HttpResponse<String> getSession(String token) throws IOException, InterruptedException {
        return send(request("/api/v1/session").header("Cookie", "CL_GUEST=" + token).build());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
