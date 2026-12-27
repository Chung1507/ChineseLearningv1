package com.chineselearning;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.chineselearning.common.Accounts;
import com.chineselearning.common.Reauthentication;
import com.chineselearning.service.GuestSessionService;
import com.chineselearning.service.RetentionJob;
import com.chineselearning.service.SystemSettings;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"app.google.client-id=example.apps.googleusercontent.com",
    "app.google.client-secret=test-only", "app.retention.interval-ms=3600000"})
class SystemCompletionTests {
    private static final String ADMIN = "/api/v1/admin";
    private static final String ME = "/api/v1/me";
    private static final String ATTEMPTS = "/api/v1/attempts";
    @Autowired private WebApplicationContext context;
    @Autowired private Accounts accounts;
    @Autowired private JdbcTemplate db;
    @Autowired private ObjectMapper json;
    @Autowired private SystemSettings settings;
    @Autowired private RetentionJob retention;
    @Autowired private GuestSessionService guests;
    private MockMvc mvc;

    @BeforeEach
    void setUp() { mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); }

    @Test
    void administratorsFindUsersAndCannotRestoreAnOldSessionByUnlocking() throws Exception {
        var admin = user(true);
        var learner = user(false);
        var old = session(learner.identity());
        try {
            mvc.perform(get(ADMIN + "/users").session(admin.session()).param("q", learner.identity().getEmail()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(learner.id().toString()))
                .andExpect(jsonPath("$.items[0].attempts").doesNotExist());
            mvc.perform(get(ADMIN + "/users").session(learner.session())).andExpect(status().isForbidden());
            var secretAttempt = attempt(learner.id(), null, "SUBMITTED", OffsetDateTime.now());
            mvc.perform(get(ATTEMPTS + "/" + secretAttempt + "/result").session(admin.session())).andExpect(status().isNotFound());
            adminAction(admin, learner, "LOCK");
            adminAction(admin, learner, "UNLOCK");
            mvc.perform(get(ME).session(old)).andExpect(status().isOk()).andExpect(jsonPath("$.user").doesNotExist());
            assertThat(old.isInvalid()).isTrue();
            var fresh = session(learner.identity());
            mvc.perform(get(ME).session(fresh)).andExpect(jsonPath("$.user.role").value("USER"));
            adminAction(admin, learner, "REVOKE");
            mvc.perform(get(ME).session(fresh)).andExpect(jsonPath("$.user").doesNotExist());
            var protectedSession = admin.session();
            var adminAccount = accounts.find(admin.identity(), false).orElseThrow();
            var now = Instant.now();
            Reauthentication.start(protectedSession, adminAccount, now);
            assertThat(Reauthentication.complete(protectedSession, adminAccount, now, now)).isTrue();
            mvc.perform(body(delete(ME).session(protectedSession), Map.of("confirmation","DELETE_ACCOUNT")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_ADMIN"));
        } finally { clean(learner.id()); clean(admin.id()); }
    }

    @Test
    void settingsAuditAndNewAttemptSnapshotRespectValidatedRules() throws Exception {
        var admin = user(true);
        var learner = user(false);
        var original = settings.read(false);
        String originalStoredPolicy = db.queryForObject("SELECT policy::text FROM system_setting WHERE id=1", String.class);
        var stimulus = UUID.fromString("c3010000-0000-4000-8000-000000000003");
        String cacheKey = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
            .digest("espeak-ng|1|cmn|zh-CN|我叫李明。我是学生。".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        int inserted = db.update("INSERT INTO stimulus_audio_cache(cache_key,audio) VALUES (?,?) ON CONFLICT DO NOTHING",
            cacheKey, java.util.HexFormat.of().parseHex("524946462600000057415645666d74201000000001000100401f0000803e00000200100064617461020000000000"));
        try {
            var invalid = new SystemSettings.Policy(11, 20, 35, 3, 7, 30, 365, 7);
            mvc.perform(body(put(ADMIN + "/settings").session(admin.session()), options(original.revision(), invalid)))
                .andExpect(status().isBadRequest());
            var first = new SystemSettings.Policy(3, 20, 35, 3, 7, 30, 365, 7);
            mvc.perform(body(put(ADMIN + "/settings").session(admin.session()), options(original.revision(), first)))
                .andExpect(status().isOk());
            UUID firstAttempt = createListening(learner.session(), 20);
            var expires = db.queryForObject("SELECT expires_at::text FROM attempt WHERE id=?", String.class, firstAttempt);
            var second = new SystemSettings.Policy(3, 20, 10, 1, 7, 30, 365, 7);
            mvc.perform(body(put(ADMIN + "/settings").session(admin.session()), options(original.revision(), second)))
                .andExpect(status().isConflict());
            mvc.perform(body(put(ADMIN + "/settings").session(admin.session()), options(original.revision() + 1, second)))
                .andExpect(status().isOk());
            mvc.perform(get(ADMIN + "/settings/audit").session(admin.session())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("SETTINGS_UPDATED"));
            mvc.perform(body(post(ATTEMPTS).session(learner.session()), configuration("TEST", 20)))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("SYSTEM_ATTEMPT_LIMIT"));
            UUID nextAttempt = createListening(learner.session(), 5);
            assertThat(audioRule(firstAttempt)).isEqualTo("3");
            assertThat(audioRule(nextAttempt)).isEqualTo("1");
            assertThat(db.queryForObject("SELECT expires_at::text FROM attempt WHERE id=?", String.class, firstAttempt)).isEqualTo(expires);
            String oldAudio = ATTEMPTS + "/" + firstAttempt + "/audio/" + stimulus + "/play";
            String newAudio = ATTEMPTS + "/" + nextAttempt + "/audio/" + stimulus + "/play";
            for (int remaining = 2; remaining >= 0; remaining--) {
                mvc.perform(post(oldAudio).session(learner.session()).with(csrf())).andExpect(status().isOk())
                    .andExpect(header().string("X-Audio-Plays-Remaining", Integer.toString(remaining)));
            }
            mvc.perform(post(oldAudio).session(learner.session()).with(csrf())).andExpect(status().isConflict());
            mvc.perform(post(newAudio).session(learner.session()).with(csrf())).andExpect(status().isOk())
                .andExpect(header().string("X-Audio-Plays-Remaining", "0"));
            mvc.perform(post(newAudio).session(learner.session()).with(csrf())).andExpect(status().isConflict());
        } finally {
            db.update("UPDATE system_setting SET revision=?,policy=CAST(? AS jsonb) WHERE id=1",
                original.revision(), originalStoredPolicy);
            db.update("DELETE FROM audit_event WHERE actor_id=?", admin.id());
            if (inserted > 0) db.update("DELETE FROM stimulus_audio_cache WHERE cache_key=?",cacheKey);
            clean(learner.id()); clean(admin.id());
        }
    }

    @Test
    void retentionCascadesOnlyExpiredDataAndCanRunAgain() {
        var learner = user(false);
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        var guestId = db.queryForObject("""
            INSERT INTO guest_session(token_hash,last_active_at) VALUES (?,?) RETURNING id
            """, UUID.class, UUID.randomUUID().toString(), now.minusDays(8));
        try {
            var oldGuest = attempt(null, guestId, "IN_PROGRESS", now.minusDays(8));
            var old = attempt(learner.id(), null, "SUBMITTED", now.minusDays(366));
            var oldInactive = attempt(learner.id(), null, "IN_PROGRESS", now.minusDays(31));
            var oldCancelled = attempt(learner.id(), null, "CANCELLED", now.minusDays(8));
            var kept = attempt(learner.id(), null, "SUBMITTED", now.minusDays(10));
            var version = db.queryForObject("SELECT id FROM question_version WHERE stimulus_version_id IS NOT NULL AND skill='LISTENING' LIMIT 1", UUID.class);
            var question = db.queryForObject("""
                INSERT INTO attempt_question(attempt_id,question_version_id,position,max_score,context_snapshot)
                VALUES (?,?,1,1,'{}') RETURNING id
                """, UUID.class, old, version);
            db.update("INSERT INTO attempt_answer(attempt_question_id,answer_data,revision) VALUES (?,'{}',1)",question);
            db.update("""
                INSERT INTO attempt_audio_playback(attempt_id,stimulus_id,played)
                SELECT ?,stimulus_version_id,1 FROM question_version WHERE id=?
                """,old,version);

            retention.clean(now);
            for (UUID removed : List.of(oldGuest, old, oldInactive, oldCancelled)) assertThat(exists(removed)).isFalse();
            assertThat(exists(kept)).isTrue();
            assertThat(db.queryForObject("SELECT count(*) FROM guest_session WHERE id=?", Integer.class,guestId)).isZero();
            assertThat(db.queryForObject("SELECT count(*) FROM attempt_answer WHERE attempt_question_id=?",Integer.class,question)).isZero();
            assertThat(db.queryForObject("SELECT count(*) FROM attempt_audio_playback WHERE attempt_id=?",Integer.class,old)).isZero();
            assertThat(db.queryForObject("SELECT count(*) FROM question_version WHERE id=?",Integer.class,version)).isEqualTo(1);
            retention.clean(now);
            assertThat(exists(kept)).isTrue();
        } finally {
            clean(learner.id());
            db.update("DELETE FROM attempt WHERE guest_session_id=?", guestId);
            db.update("DELETE FROM guest_session WHERE id=?",guestId);
        }
    }

    @Test
    void historyDeletionIsForbiddenAndAccountDeletionRequiresFreshIdentityProof() throws Exception {
        var learner = user(false);
        var foreign = user(false);
        var time = OffsetDateTime.now(ZoneOffset.UTC);
        var old = attempt(learner.id(),null,"SUBMITTED",time);
        var active = attempt(learner.id(),null,"IN_PROGRESS",time);
        var other = attempt(foreign.id(),null,"SUBMITTED",time);
        var secondDevice = session(learner.identity());
        UUID recreated = null;
        try {
            mvc.perform(body(delete(ME + "/history/" + old).session(learner.session()), confirmation("DELETE_ATTEMPT")))
                .andExpect(status().isForbidden());
            mvc.perform(body(delete(ME + "/history").session(learner.session()), confirmation("DELETE_HISTORY")))
                .andExpect(status().isForbidden());
            assertThat(exists(old)).isTrue();
            assertThat(exists(active)).isTrue();
            assertThat(exists(other)).isTrue();
            mvc.perform(body(delete(ME).session(learner.session()), confirmation("DELETE_ACCOUNT")))
                .andExpect(status().isForbidden());
            mvc.perform(post(ME + "/delete-reauth").session(learner.session()).with(csrf())).andExpect(status().isOk());
            var redirect = mvc.perform(get("/oauth2/authorization/google-reauth").session(learner.session()))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
            assertThat(redirect).contains("max_age=0", "auth_time", "redirect_uri");
            var account = accounts.find(learner.identity(), false).orElseThrow();
            var now = Instant.now();
            assertThat(Reauthentication.complete(learner.session(), account, now.minusSeconds(600), now)).isFalse();
            Reauthentication.start(learner.session(), account, now);
            assertThat(Reauthentication.complete(learner.session(), accounts.find(foreign.identity(),false).orElseThrow(),now,now)).isFalse();
            Reauthentication.start(learner.session(), account, now);
            assertThat(Reauthentication.complete(learner.session(), account, now, now)).isTrue();
            mvc.perform(body(delete(ME).session(learner.session()), confirmation("DELETE_ACCOUNT"))).andExpect(status().isNoContent());
            assertThat(exists(active)).isFalse();
            assertThat(accounts.find(learner.identity(), false)).isEmpty();
            recreated = accounts.register(learner.identity()).id();
            assertThat(recreated).isNotEqualTo(learner.id());
            mvc.perform(get(ME).session(secondDevice)).andExpect(jsonPath("$.user").doesNotExist());
            assertThat(secondDevice.isInvalid()).isTrue();
        } finally { clean(learner.id()); clean(foreign.id()); if (recreated != null) clean(recreated); }
    }

    @Test
    void reportOmitsUntestedGroupsAndRetryWrongCreatesANewPracticeFromPartialAnswer() throws Exception {
        String guestToken = guests.initialize(null);
        UUID guestId = guests.resolveCurrentGuestId(guestToken).orElseThrow();
        var cookie = new Cookie("CL_GUEST", guestToken);
        try {
            var created = mvc.perform(body(post(ATTEMPTS).cookie(cookie), configuration("TEST", 10)))
                .andExpect(status().isCreated()).andReturn();
            String id = read(created,"$.attemptId");
            var detail = mvc.perform(get(ATTEMPTS + "/" + id).cookie(cookie)).andExpect(status().isOk()).andReturn();
            List<Map<String,Object>> questions = read(detail,"$.questions");
            String questionId = (String) questions.stream().filter(question ->
                "FILL_IN_BLANK".equals(((Map<?,?>) question.get("content")).get("type"))).findFirst().orElseThrow().get("questionId");
            mvc.perform(body(put(ATTEMPTS + "/" + id + "/answers/" + questionId).cookie(cookie),
                Map.of("answer",Map.of("map",Map.of("first","是")),"revision",0))).andExpect(status().isOk());
            mvc.perform(post(ATTEMPTS + "/" + id + "/submit").cookie(cookie).with(csrf())).andExpect(status().isOk());
            var report = mvc.perform(get(ATTEMPTS + "/" + id + "/result").cookie(cookie)).andExpect(status().isOk())
                .andExpect(jsonPath("$.bySkill.length()").value(1)).andExpect(jsonPath("$.bySkill[0].id").value("GRAMMAR"))
                .andExpect(jsonPath("$.bySkill[0].gradedCount").value(1)).andExpect(jsonPath("$.partiallyCorrect").value(1)).andReturn();
            var retry = mvc.perform(post(ATTEMPTS + "/" + id + "/retry-wrong").cookie(cookie).with(csrf()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.questionCount").value(1)).andReturn();
            String next = read(retry,"$.attemptId");
            assertThat(next).isNotEqualTo(id);
            mvc.perform(get(ATTEMPTS + "/" + next).cookie(cookie)).andExpect(jsonPath("$.mode").value("PRACTICE"));
            assertThat(mvc.perform(get(ATTEMPTS + "/" + id + "/result").cookie(cookie)).andReturn().getResponse().getContentAsString())
                .isEqualTo(report.getResponse().getContentAsString());
        } finally {
            db.update("DELETE FROM attempt WHERE guest_session_id=?",guestId);
            db.update("DELETE FROM guest_session WHERE id=?",guestId);
        }
    }

    private void adminAction(User admin, User target, String action) throws Exception {
        mvc.perform(body(put(ADMIN + "/users/" + target.id()).session(admin.session()),Map.of("action",action)))
            .andExpect(status().isOk());
    }

    private UUID createListening(MockHttpSession session, int duration) throws Exception {
        var config = new java.util.HashMap<>(configuration("TEST", duration));
        config.put("skills", List.of("LISTENING"));
        config.put("questionCount", 1);
        var result = mvc.perform(body(post(ATTEMPTS).session(session),config))
            .andExpect(status().isCreated()).andReturn();
        return UUID.fromString(read(result,"$.attemptId"));
    }

    private static Map<String,Object> configuration(String mode, int duration) {
        return Map.of("mode",mode,"durationMinutes",duration,"questionCount",2,"skills",List.of("GRAMMAR"),
            "scope",Map.of("lessonIds",List.of("c3010000-0000-4000-8000-000000000001")));
    }

    private static Map<String,Object> options(int revision,SystemSettings.Policy policy) {
        return Map.of("revision",revision,"policy",policy);
    }

    private static Map<String,String> confirmation(String value) { return Map.of("confirmation",value); }

    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request,Object value) {
        return request.with(csrf()).contentType("application/json").content(json.writeValueAsString(value));
    }

    private String audioRule(UUID id) {
        return db.queryForObject("SELECT config_snapshot#>>'{rules,policy,testAudioPlays}' FROM attempt WHERE id=?",String.class,id);
    }

    private UUID attempt(UUID user, UUID guest, String status, OffsetDateTime time) {
        return db.queryForObject("""
            INSERT INTO attempt(user_id,guest_session_id,mode,status,config_snapshot,max_score,last_active_at,finished_at,earned_score)
            VALUES (?,?, 'PRACTICE', ?, '{}', 1, ?, ?, 0) RETURNING id
            """,UUID.class,user,guest,status,time,time);
    }

    private boolean exists(UUID id) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM attempt WHERE id=?)",Boolean.class,id));
    }

    private void clean(UUID id) {
        db.update("DELETE FROM attempt WHERE user_id=?",id);
        db.update("DELETE FROM app_user WHERE id=?",id);
    }

    private record User(UUID id, OidcUser identity, MockHttpSession session) {}

    private User user(boolean admin) {
        String sub = UUID.randomUUID().toString();
        var token = OidcIdToken.withTokenValue("system-test-token").issuer("https://accounts.google.com").subject(sub)
            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300)).claim("email",sub+"@example.test").build();
        var principal = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")),token);
        var registered = accounts.register(principal);
        if (admin) db.update("UPDATE app_user SET role='ADMIN' WHERE id=?",registered.id());
        return new User(registered.id(),principal,session(principal));
    }

    private MockHttpSession session(OidcUser principal) {
        var identity = new Accounts.SessionIdentity(principal,accounts.find(principal,false).orElseThrow());
        var auth = new OAuth2AuthenticationToken(identity,identity.getAuthorities(),"google");
        var session = new MockHttpSession(context.getServletContext());
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,new SecurityContextImpl(auth));
        return session;
    }

    private static <T> T read(MvcResult result,String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8),path);
    }
}
