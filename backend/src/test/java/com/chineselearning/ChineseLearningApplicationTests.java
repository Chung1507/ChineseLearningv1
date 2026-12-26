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
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "debug=true")
@ExtendWith(OutputCaptureExtension.class)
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
    void historyRequiresAnAuthenticatedAccount() throws Exception {
        assertThat(get("/api/v1/attempts").statusCode()).isEqualTo(401);
    }

    @Test
    void testExpiresAndGradesOnlySavedAnswersWithoutLeakingFeedback() throws Exception {
        var owner = guest();
        try (var attempt = new PracticeFixture(owner, 2)) {
            jdbc.update("UPDATE attempt SET mode = 'TEST', expires_at = now() + interval '1 minute' WHERE id = ?", attempt.id);
            String root = "/api/v1/attempts/" + attempt.id;
            String question = attempt.questions.getFirst().toString();
            String answer = root + "/answers/" + question;
            String input = "{\"answer\":{\"text\":\"学生\"},\"revision\":0}";
            assertThat(read(call(owner, "PUT", answer, input), 200, "$.revision")).isEqualTo(1);
            assertThat(call(owner, "PUT", answer, "{\"answer\":{\"text\":\"老师\"},\"revision\":0}").statusCode())
                .isEqualTo(409);
            var flag = call(owner, "PUT", root + "/questions/" + question + "/flag", "{\"flagged\":true}");
            assertThat(read(flag, 200, "$.flagged")).isEqualTo(true);
            assertThat(flag.body()).doesNotContain("correctAnswer", "gradingStatus", "explanation");
            assertThat(call(owner, "POST", answer + "/confirm", null).statusCode()).isEqualTo(409);
            assertThat(call(owner, "GET", root, null).body()).doesNotContain("correctAnswer", "gradingStatus", "explanation");
            assertThat(call(owner, "GET", root + "/result", null).statusCode()).isEqualTo(409);

            jdbc.update("UPDATE attempt SET expires_at = clock_timestamp() WHERE id = ?", attempt.id);
            assertThat(call(owner, "PUT", answer, "{\"answer\":{\"text\":\"老师\"},\"revision\":1}").statusCode())
                .isEqualTo(409);
            assertThat(jdbc.queryForObject("SELECT status FROM attempt WHERE id = ?", String.class, attempt.id))
                .isEqualTo("EXPIRED");
            var result = call(owner, "POST", root + "/submit", null);
            assertThat(read(result, 200, "$.status")).isEqualTo("EXPIRED");
            assertThat(read(result, 200, "$.earnedScore")).isEqualTo(1.0);
            assertThat(read(result, 200, "$.unanswered")).isEqualTo(1);
            assertThat(call(owner, "POST", root + "/submit", null).body()).isEqualTo(result.body());
            assertThat(read(call(owner, "GET", root + "/result", null), 200, "$.correct")).isEqualTo(1);
        }
    }

    @Test
    void initializesAndReusesGuestSession(CapturedOutput output) throws Exception {
        var initial = get("/api/v1/session");
        String token = guestToken(initial);
        UUID id = guestSessions.resolveCurrentGuestId(token).orElseThrow();

        assertThat(initial.headers().allValues("Set-Cookie"))
            .anySatisfy(cookie -> assertThat(cookie).startsWith("CL_GUEST=").contains("HttpOnly", "SameSite=Lax"))
            .anySatisfy(cookie -> assertThat(cookie).startsWith("JSESSIONID="));
        assertThat(initial.headers().firstValue("Cache-Control")).hasValue("no-store");
        assertThat(initial.body()).doesNotContain(token, id.toString());
        String csrfToken = JsonPath.read(initial.body(), "$.csrfToken");
        assertThat(csrfToken).isNotBlank();
        assertThat(output.getAll().contains(token) || output.getAll().contains(csrfToken))
            .as("request processing must not log guest or CSRF tokens").isFalse();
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


    @Test
    void practiceLifecycleHonorsOwnershipAndLocksConfirmedAnswers() throws Exception {
        var owner = guest();
        var other = guest();
        try (var attempt = new PracticeFixture(owner, 3); var foreign = new PracticeFixture(other, 1)) {
            String root = "/api/v1/attempts/" + attempt.id;
            String first = root + "/answers/" + attempt.questions.getFirst();
            String second = root + "/answers/" + attempt.questions.get(1);
            String input = """
                {"answer":{"text":"学生"},"revision":0}
                """;

            assertThat(call(other, "GET", root, null).statusCode()).isEqualTo(404);
            assertThat(call(other, "GET", root + "/result", null).statusCode()).isEqualTo(404);
            assertThat(call(owner, "GET", root + "/result", null).statusCode()).isEqualTo(409);
            assertThat(call(owner, "POST", root + "/retry", "{\"mode\":\"ALL_QUESTIONS\"}").statusCode())
                .isEqualTo(409);
            assertThat(call(other, "POST", root + "/cancel", null).statusCode()).isEqualTo(404);
            assertThat(call(owner, "PUT", root + "/answers/" + foreign.questions.getFirst(), input).statusCode())
                .isEqualTo(404);
            assertThat(read(call(owner, "GET", "/api/v1/attempts/active", null), 200, "$.attemptId"))
                .isEqualTo(attempt.id.toString());
            assertThat(call(owner, "PUT", first, "{\"answer\":{\"text\":3},\"revision\":0}").statusCode())
                .isEqualTo(422);
            assertThat(call(owner, "PUT", root + "/progress", "{\"position\":4}").statusCode()).isEqualTo(422);

            var draft = call(owner, "PUT", first, input);
            assertThat(read(draft, 200, "$.revision")).isEqualTo(1);
            assertThat(draft.body()).doesNotContain("correctAnswer", "explanation", "feedback", "gradingStatus");
            assertThat(call(owner, "PUT", first, input).body()).isEqualTo(draft.body());
            assertThat(call(owner, "PUT", first, "{\"answer\":{\"text\":\"老师\"},\"revision\":0}").statusCode())
                .isEqualTo(409);
            assertThat(read(call(owner, "PUT", root + "/progress", "{\"position\":2}"), 200, "$.currentPosition"))
                .isEqualTo(2);

            var restored = call(owner, "GET", root, null);
            assertThat(read(restored, 200, "$.currentPosition")).isEqualTo(2);
            assertThat(read(restored, 200, "$.questions[0].answer.text")).isEqualTo("学生");
            assertThat(restored.body()).doesNotContain("correctAnswer", "explanation");
            assertThat(read(call(owner, "GET", root + "/questions/" + attempt.questions.getFirst(), null),
                200, "$.content.text")).isEqualTo("Frozen prompt");

            var confirmed = call(owner, "POST", first + "/confirm", null);
            assertThat(read(confirmed, 200, "$.gradingStatus")).isEqualTo("CORRECT");
            assertThat(read(confirmed, 200, "$.correctAnswer.text")).isEqualTo("学生");
            assertThat(call(owner, "POST", first + "/confirm", null).body()).isEqualTo(confirmed.body());
            assertThat(call(owner, "PUT", first, input).statusCode()).isEqualTo(409);
            assertThat(call(owner, "PUT", second, input).statusCode()).isEqualTo(200);

            var submitted = call(owner, "POST", root + "/submit", null);
            assertThat(read(submitted, 200, "$.correct")).isEqualTo(1);
            assertThat(read(submitted, 200, "$.unanswered")).isEqualTo(2);
            assertThat(read(submitted, 200, "$.earnedScore")).isEqualTo(1.0);
            assertThat(read(submitted, 200, "$.scorePercentage")).isEqualTo(33.33);
            assertThat(call(owner, "POST", root + "/submit", null).body()).isEqualTo(submitted.body());
            var report = call(owner, "GET", root + "/result", null);
            assertThat(read(report, 200, "$.earnedScore")).isEqualTo(1.0);
            assertThat(read(report, 200, "$.questionCount")).isEqualTo(3);
            assertThat(read(report, 200, "$.unanswered")).isEqualTo(2);
            assertThat(read(report, 200, "$.byItem.length()")).isEqualTo(2);
            assertThat(read(report, 200, "$.byItem[0].earnedScore")).isEqualTo(1.0);
            assertThat(read(report, 200, "$.byItem[1].earnedScore")).isEqualTo(1.0);
            assertThat(read(report, 200, "$.questions[1].confirmed")).isEqualTo(false);
            assertThat(read(report, 200, "$.questions[1].userAnswer.text")).isEqualTo("学生");
            assertThat(read(report, 200, "$.questions[2].userAnswer")).isNull();
            assertThat(call(other, "POST", root + "/retry", "{\"mode\":\"ALL_QUESTIONS\"}").statusCode())
                .isEqualTo(404);
            assertThat(call(owner, "POST", root + "/retry", "{\"mode\":\"ALL_QUESTIONS\"}").statusCode())
                .isEqualTo(422);
            assertThat(call(owner, "GET", root + "/result", null).body()).isEqualTo(report.body());
            var finalDraft = call(owner, "GET", root + "/questions/" + attempt.questions.get(1), null);
            assertThat(read(finalDraft, 200, "$.gradingStatus")).isEqualTo("UNANSWERED");
            assertThat(finalDraft.body()).doesNotContain("correctAnswer");
            assertThat(call(owner, "PUT", second, input).statusCode()).isEqualTo(409);
            assertThat(call(owner, "POST", root + "/cancel", null).statusCode()).isEqualTo(409);
            assertThat(call(owner, "GET", "/api/v1/attempts/active", null).statusCode()).isEqualTo(204);

            String foreignRoot = "/api/v1/attempts/" + foreign.id;
            assertThat(call(other, "POST", foreignRoot + "/cancel", null).statusCode()).isEqualTo(204);
            assertThat(call(other, "GET", foreignRoot, null).statusCode()).isEqualTo(409);
            assertThat(call(other, "PUT", foreignRoot + "/answers/" + foreign.questions.getFirst(), input)
                .statusCode()).isEqualTo(409);
            try (var next = new PracticeFixture(other, 1)) {
                assertThat(read(call(other, "GET", "/api/v1/attempts/active", null), 200, "$.attemptId"))
                    .isEqualTo(next.id.toString());
            }
        }
    }

    @Test
    void concurrentSaveConfirmAndSubmitLeaveOneConsistentResult() throws Exception {
        var owner = guest();
        try (var attempt = new PracticeFixture(owner, 1);
             var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            String root = "/api/v1/attempts/" + attempt.id;
            String path = root + "/answers/" + attempt.questions.getFirst();
            assertThat(call(owner, "PUT", path, "{\"answer\":{\"text\":\"学生\"},\"revision\":0}").statusCode())
                .isEqualTo(200);
            var gate = new java.util.concurrent.CountDownLatch(1);
            var save = pool.submit(() -> {
                gate.await();
                return call(owner, "PUT", path, "{\"answer\":{\"text\":\"老师\"},\"revision\":1}");
            });
            var confirm = pool.submit(() -> {
                gate.await();
                return call(owner, "POST", path + "/confirm", null);
            });
            var submit = pool.submit(() -> {
                gate.await();
                return call(owner, "POST", root + "/submit", null);
            });
            gate.countDown();

            var summary = submit.get();
            assertThat(save.get().statusCode()).isIn(200, 409);
            var confirmation = confirm.get();
            assertThat(confirmation.statusCode()).isIn(200, 409);
            var detail = call(owner, "GET", root + "/questions/" + attempt.questions.getFirst(), null);
            assertThat(read(summary, 200, "$.earnedScore")).isEqualTo(read(detail, 200, "$.earnedScore"));
            assertThat(read(summary, 200, "$.unanswered")).isEqualTo(confirmation.statusCode() == 409 ? 1 : 0);
            assertThat(call(owner, "POST", root + "/submit", null).body()).isEqualTo(summary.body());
        }
    }

    @Test
    void testListeningKeepsTranscriptPrivateAndSharesTwoAtomicPlays() throws Exception {
        var preview = call(guest(), "POST", "/api/v1/attempts/preview", """
            {"scope": {}, "mode": "TEST", "questionCount": 1, "skills": ["LISTENING"]}
            """);
        assertThat(read(preview, 422, "$.code")).isEqualTo("INVALID_SCOPE");
        var owner = guest();
        var other = guest();
        UUID stimulus = jdbc.queryForObject("""
            INSERT INTO stimulus_version(external_id, version_no, kind, text_content)
            VALUES (?, 1, 'LISTENING', 'TRANSCRIPT_ONLY') RETURNING id
            """, UUID.class, "audio-test-" + UUID.randomUUID());
        String cacheKey = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest("espeak-ng|1|cmn|zh-CN|TRANSCRIPT_ONLY".getBytes(StandardCharsets.UTF_8)));
        try (var attempt = new PracticeFixture(owner, 2)) {
            jdbc.update("UPDATE attempt SET mode = 'TEST' WHERE id = ?", attempt.id);
            jdbc.update("""
                UPDATE question_version SET skill = 'LISTENING', stimulus_version_id = ?
                WHERE id IN (SELECT question_version_id FROM attempt_question WHERE attempt_id = ?)
                """, stimulus, attempt.id);
            String root = "/api/v1/attempts/" + attempt.id;
            String play = root + "/audio/" + stimulus + "/play";
            assertThat(call(other, "POST", play, null).statusCode()).isEqualTo(404);
            assertThat(call(owner, "POST", root + "/audio/" + UUID.randomUUID() + "/play", null).statusCode())
                .isEqualTo(404);
            var unavailable = call(owner, "POST", play, null);
            assertThat(unavailable.statusCode()).isEqualTo(503);
            assertThat(unavailable.body()).doesNotContain("TRANSCRIPT_ONLY");
            assertThat(call(owner, "GET", root, null).body()).doesNotContain("TRANSCRIPT_ONLY");

            byte[] wav = HexFormat.of().parseHex("524946462600000057415645666d74201000000001000100401f0000803e00000200100064617461020000000000");
            jdbc.update("INSERT INTO stimulus_audio_cache(cache_key, audio) VALUES (?, ?)", cacheKey, wav);
            try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
                var first = executor.submit(() -> call(owner, "POST", play, null));
                var second = executor.submit(() -> call(owner, "POST", play, null));
                var third = executor.submit(() -> call(owner, "POST", play, null));
                var responses = java.util.List.of(first.get(), second.get(), third.get());
                assertThat(responses.stream().map(HttpResponse::statusCode).toList()).containsExactlyInAnyOrder(200, 200, 409);
                assertThat(responses.stream().flatMap(response -> response.headers().firstValue("X-Audio-Plays-Remaining").stream())
                    .toList()).containsExactlyInAnyOrder("0", "1");
                assertThat(responses).allMatch(response -> !response.body().contains("TRANSCRIPT_ONLY"));
            }
            assertThat(read(call(owner, "POST", root + "/submit", null), 200, "$.maxScore")).isEqualTo(2.0);
            assertThat(read(call(owner, "GET", root + "/result", null), 200, "$.bySkill.length()")).isEqualTo(1);
            assertThat(call(owner, "POST", play, null).statusCode()).isEqualTo(409);
        } finally {
            jdbc.update("DELETE FROM stimulus_audio_cache WHERE cache_key = ?", cacheKey);
            jdbc.update("DELETE FROM stimulus_version WHERE id = ?", stimulus);
        }
    }

    private Guest guest() throws Exception {
        var response = get("/api/v1/session");
        var cookie = response.headers().allValues("Set-Cookie").stream()
            .map(value -> value.split(";", 2)[0]).collect(java.util.stream.Collectors.joining("; "));
        return new Guest(guestSessions.resolveCurrentGuestId(guestToken(response)).orElseThrow(),
            cookie, JsonPath.read(response.body(), "$.csrfHeaderName"), JsonPath.read(response.body(), "$.csrfToken"));
    }

    private HttpResponse<String> call(Guest guest, String method, String path, String body) throws Exception {
        var req = request(path).header("Cookie", guest.cookie()).header(guest.csrfHeader(), guest.csrfToken());
        return send(req.header("Content-Type", "application/json").method(method, body == null
            ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private static Object read(HttpResponse<String> response, int status, String path) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        return JsonPath.read(response.body(), path);
    }

    private record Guest(UUID id, String cookie, String csrfHeader, String csrfToken) {}

    private final class PracticeFixture implements AutoCloseable {
        private final UUID id;
        private final java.util.List<UUID> questions = new java.util.ArrayList<>();
        private final java.util.List<UUID> bankQuestions = new java.util.ArrayList<>();

        PracticeFixture(Guest guest, int count) {
            id = jdbc.queryForObject("""
                INSERT INTO attempt (guest_session_id, mode, config_snapshot, max_score)
                VALUES (?, 'PRACTICE', '{}', ?) RETURNING id
                """, UUID.class, guest.id(), count);
            for (int position = 1; position <= count; position++) {
                UUID question = jdbc.queryForObject("INSERT INTO question (external_id) VALUES (?) RETURNING id",
                    UUID.class, "attempt-test-" + UUID.randomUUID());
                bankQuestions.add(question);
                UUID version = jdbc.queryForObject("""
                    INSERT INTO question_version (question_id, version_no, skill, type, prompt, answer_key, explanation)
                    VALUES (?, 1, 'VOCABULARY', 'HANZI_INPUT', '{"text":"Original prompt"}',
                        '{"text":"学生"}', 'Explanation') RETURNING id
                    """, UUID.class, question);
                String snapshot = """
                    {"question":{"questionId":"%s","questionVersionId":"%s","versionNo":1,"type":"HANZI_INPUT",
                    "skill":"VOCABULARY","text":"Frozen prompt","options":[]},
                    "labels":{"items":[
                    {"id":"00000000-0000-0000-0000-000000000001","hanzi":"学生","pinyin":"xuéshēng","meaningVi":"học sinh"},
                    {"id":"00000000-0000-0000-0000-000000000002","hanzi":"老师","pinyin":"lǎoshī","meaningVi":"giáo viên"}
                    ]}}
                    """.formatted(question, version);
                questions.add(jdbc.queryForObject("""
                    INSERT INTO attempt_question (attempt_id, question_version_id, position, max_score, context_snapshot)
                    VALUES (?, ?, ?, 1, CAST(? AS jsonb)) RETURNING id
                    """, UUID.class, id, version, position, snapshot));
            }
        }

        @Override
        public void close() {
            jdbc.update("DELETE FROM attempt WHERE id = ?", id);
            for (UUID question : bankQuestions) {
                jdbc.update("DELETE FROM question_version WHERE question_id = ?", question);
                jdbc.update("DELETE FROM question WHERE id = ?", question);
            }
        }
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
