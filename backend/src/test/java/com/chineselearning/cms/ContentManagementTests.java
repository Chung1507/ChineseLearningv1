package com.chineselearning.cms;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.chineselearning.common.Accounts;
import com.chineselearning.cms.CmsWorkbook.Entry;
import com.chineselearning.cms.CmsWorkbook.Sheet;
import com.jayway.jsonpath.JsonPath;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class ContentManagementTests {
    private static final String ROOT = "/api/v1/admin/cms";
    private static final String VOCAB = "HSK3:VOCABULARY";
    private static final String GRAMMAR = "HSK3:GRAMMAR";
    @Autowired private WebApplicationContext context;
    @Autowired private Accounts accounts;
    @Autowired private JdbcTemplate db;
    @Autowired private ObjectMapper json;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void guardUsesDatabaseRoleAndInvalidWorkbookWritesNothing() throws Exception {
        var admin = account(true);
        var user = account(false);
        try {
            mvc.perform(get(ROOT + "/batches")).andExpect(status().isUnauthorized());
            mvc.perform(get(ROOT + "/batches").session(user.session())).andExpect(status().isForbidden());
            mvc.perform(post(ROOT + "/batches").session(admin.session())).andExpect(status().isForbidden());
            var template = mvc.perform(get(ROOT + "/template").session(admin.session())).andExpect(status().isOk())
                .andExpect(header().exists("Content-Disposition")).andReturn();
            try (var workbook = new XSSFWorkbook(new java.io.ByteArrayInputStream(template.getResponse().getContentAsByteArray()))) {
                assertThat(workbook.getNumberOfSheets()).isEqualTo(10);
            }

            long batches = db.queryForObject("SELECT count(*) FROM cms_batch", Long.class);
            UUID before = active(VOCAB);
            var draft = fixture("invalid-" + UUID.randomUUID());
            mvc.perform(multipart(ROOT + "/import").file(file("formula.xlsx", xlsx(draft, true)))
                .session(admin.session()).with(csrf())).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.issues[0].sheet").value("QUESTIONS"))
                .andExpect(jsonPath("$.issues[0].row").value(2))
                .andExpect(jsonPath("$.issues[0].column").value("prompt"));
            var wrong = withSheet(draft, Sheet.QUESTION_ANSWERS, List.of(
                row(2, "question_id", draft.rows(Sheet.QUESTIONS).getFirst().get("external_id"), "answer", "{\"optionId\":\"wrong\"}"),
                draft.rows(Sheet.QUESTION_ANSWERS).get(1), draft.rows(Sheet.QUESTION_ANSWERS).get(2)));
            mvc.perform(multipart(ROOT + "/import").file(file("bad-answer.xlsx", xlsx(wrong, false)))
                .session(admin.session()).with(csrf())).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.issues[0].sheet").value("QUESTION_ANSWERS"))
                .andExpect(jsonPath("$.issues[0].row").value(2))
                .andExpect(jsonPath("$.issues[0].column").value("answer"));
            mvc.perform(multipart(ROOT + "/import").file(file("bad-extension.xlsm", xlsx(draft, false)))
                .session(admin.session()).with(csrf())).andExpect(status().isUnprocessableContent());
            assertThat(db.queryForObject("SELECT count(*) FROM cms_batch", Long.class)).isEqualTo(batches);
            assertThat(active(VOCAB)).isEqualTo(before);
            db.update("UPDATE app_user SET role = 'USER' WHERE id = ?", admin.id());
            mvc.perform(get(ROOT + "/batches").session(admin.session())).andExpect(status().isForbidden());
        } finally {
            db.update("DELETE FROM app_user WHERE id IN (?, ?)", admin.id(), user.id());
        }
    }

    @Test
    void publishSupplementAndOverlappingRollbackPreservePinnedAttempt() throws Exception {
        var admin = account(true);
        var beforeVocab = active(VOCAB);
        var beforeGrammar = active(GRAMMAR);
        String prefix = "test-" + UUID.randomUUID();
        var workbook = fixture(prefix);
        String first = prefix + "-1";
        String second = prefix + "-2";
        String third = prefix + "-3";
        UUID batchA = null;
        UUID batchB = null;
        UUID attemptId = null;
        try {
            var imported = mvc.perform(multipart(ROOT + "/import").file(file("valid.xlsx", xlsx(workbook, false)))
                .session(admin.session()).with(csrf())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT")).andReturn();
            batchA = UUID.fromString(read(imported, "$.id"));
            assertThat(active(VOCAB)).isEqualTo(beforeVocab);
            action(admin, batchA, "review", new CmsService.ReviewRequest(0, List.of(first), "APPROVED", "Reviewed"), 200);
            action(admin, batchA, "publish", new CmsService.Revision(1), 200);
            UUID releasedA = active(VOCAB);
            UUID grammarA = active(GRAMMAR);
            assertThat(releasedA).isNotNull().isNotEqualTo(beforeVocab);
            assertThat(grammarA).isNotNull().isNotEqualTo(beforeGrammar);
            assertThat(membership(releasedA)).isEqualTo(1);
            assertThat(membership(grammarA)).isZero();

            UUID lesson = db.queryForObject("SELECT id FROM public_lesson WHERE cms_batch_id = ?", UUID.class, batchA);
            var guest = mvc.perform(get("/api/v1/session")).andExpect(status().isOk()).andReturn();
            var cookie = guest.getResponse().getCookie("CL_GUEST");
            if (cookie == null) {
                String header = guest.getResponse().getHeaders("Set-Cookie").stream()
                    .filter(value -> value.startsWith("CL_GUEST=")).findFirst().orElseThrow();
                cookie = new jakarta.servlet.http.Cookie("CL_GUEST", header.split("[=;]")[1]);
            }
            var created = mvc.perform(post("/api/v1/attempts").cookie(cookie).with(csrf())
                .contentType("application/json").content(json.writeValueAsString(Map.of(
                    "mode", "PRACTICE", "scope", Map.of("lessonIds", List.of(lesson)), "skills", List.of("VOCABULARY"),
                    "questionCount", 1)))).andExpect(status().isCreated()).andReturn();
            attemptId = UUID.fromString(read(created, "$.attemptId"));
            String attemptPath = "/api/v1/attempts/" + attemptId;
            var original = mvc.perform(get(attemptPath).cookie(cookie)).andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].content.text").value("Original prompt")).andReturn();
            String attemptQuestion = read(original, "$.questions[0].questionId");
            String pinned = read(original, "$.questions[0].content.questionVersionId");

            action(admin, batchA, "review", new CmsService.ReviewRequest(2, List.of(second, third), "APPROVED", "Bulk"), 200);
            action(admin, batchA, "publish", new CmsService.Revision(3), 200);
            assertThat(active(VOCAB)).isEqualTo(releasedA);
            assertThat(membership(releasedA)).isEqualTo(2);
            assertThat(membership(grammarA)).isEqualTo(1);

            var draft = mvc.perform(post(ROOT + "/batches").param("copyFrom", batchA.toString())
                .session(admin.session()).with(csrf())).andExpect(status().isCreated()).andReturn();
            batchB = UUID.fromString(read(draft, "$.id"));
            var subset = new LinkedHashMap<>(workbook.sheets());
            subset.put("METADATA", metadata("VOCABULARY", "false"));
            subset.put("QUESTIONS", List.of(row(2, "external_id", first, "lesson_id", "L1", "skill", "VOCABULARY",
                "type", "SINGLE_CHOICE", "prompt", "Changed prompt", "explanation", "Changed explanation")));
            subset.put("QUESTION_OPTIONS", workbook.rows(Sheet.QUESTION_OPTIONS));
            subset.put("QUESTION_ANSWERS", List.of(workbook.rows(Sheet.QUESTION_ANSWERS).getFirst()));
            subset.put("QUESTION_KNOWLEDGE", List.of(workbook.rows(Sheet.QUESTION_KNOWLEDGE).getFirst()));
            save(admin, batchB, 0, new CmsWorkbook(subset), 200);
            save(admin, batchB, 0, new CmsWorkbook(subset), 409);
            action(admin, batchB, "review", new CmsService.ReviewRequest(1, List.of(first), "APPROVED", null), 200);
            action(admin, batchB, "publish", new CmsService.Revision(2), 409)
                .andExpect(jsonPath("$.code").value("CMS_RIGHTS_REQUIRED"));
            subset.put("METADATA", metadata("VOCABULARY", "true"));
            save(admin, batchB, 2, new CmsWorkbook(subset), 200)
                .andExpect(jsonPath("$.reviews").isEmpty());
            action(admin, batchB, "review", new CmsService.ReviewRequest(3, List.of(first), "APPROVED", null), 200);
            action(admin, batchB, "publish", new CmsService.Revision(4), 200);
            UUID releasedB = active(VOCAB);
            assertThat(releasedB).isNotEqualTo(releasedA);
            assertThat(db.queryForObject("""
                SELECT q.version_no FROM question_version q JOIN release_question r ON r.question_version_id = q.id
                WHERE r.release_id = ?
                """, Integer.class, releasedB)).isEqualTo(2);
            assertThat(db.queryForObject("""
                SELECT q.source_metadata->>'license' FROM question_version q JOIN release_question r ON r.question_version_id = q.id
                WHERE r.release_id = ?
                """, String.class, releasedB)).isEqualTo("Original");

            action(admin, batchA, "rollback", new CmsService.Revision(4), 409)
                .andExpect(jsonPath("$.code").value("CMS_SCOPE_OVERLAP"))
                .andExpect(jsonPath("$.scopes[0]").value(VOCAB));
            assertThat(active(VOCAB)).isEqualTo(releasedB);
            assertThat(active(GRAMMAR)).isEqualTo(grammarA);
            mvc.perform(get(attemptPath).cookie(cookie)).andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].content.questionVersionId").value(pinned))
                .andExpect(jsonPath("$.questions[0].content.text").value("Original prompt"));
            mvc.perform(put(attemptPath + "/answers/" + attemptQuestion).cookie(cookie).with(csrf())
                    .contentType("application/json").content("{\"answer\":{\"optionId\":\"a\"},\"revision\":0}"))
                .andExpect(status().isOk());
            mvc.perform(post(attemptPath + "/answers/" + attemptQuestion + "/confirm").cookie(cookie).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.gradingStatus").value("CORRECT"));

            action(admin, batchB, "rollback", new CmsService.Revision(5), 200);
            assertThat(active(VOCAB)).isEqualTo(releasedA);
            assertThat(membership(releasedA)).isEqualTo(2);
            action(admin, batchA, "rollback", new CmsService.Revision(4), 200);
            assertThat(active(VOCAB)).isEqualTo(beforeVocab);
            assertThat(active(GRAMMAR)).isEqualTo(beforeGrammar);
            mvc.perform(get("/api/v1/lessons/" + lesson)).andExpect(status().isNotFound());
            mvc.perform(get(attemptPath).cookie(cookie)).andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].content.questionVersionId").value(pinned));
        } finally {
            if (attemptId != null) db.update("DELETE FROM attempt WHERE id = ?", attemptId);
            clean(batchB);
            clean(batchA);
            db.update("DELETE FROM question WHERE external_id LIKE ?", "cms:HSK3:%:" + prefix + "%");
            db.update("DELETE FROM app_user WHERE id = ?", admin.id());
        }
    }

    @Test
    void administratorCanCreateEditAndDeleteDraftRowsWithoutTouchingBank() throws Exception {
        var admin = account(true);
        UUID id = null;
        try {
            UUID before = active(VOCAB);
            var created = mvc.perform(post(ROOT + "/batches").session(admin.session()).with(csrf()))
                .andExpect(status().isCreated()).andReturn();
            id = UUID.fromString(read(created, "$.id"));
            var draft = fixture("manual-" + UUID.randomUUID());
            save(admin, id, 0, draft, 200).andExpect(jsonPath("$.workbook.sheets.QUESTIONS.length()").value(3));
            var edited = withSheet(draft, Sheet.QUESTIONS, draft.rows(Sheet.QUESTIONS).subList(0, 2));
            save(admin, id, 1, edited, 200).andExpect(jsonPath("$.workbook.sheets.QUESTIONS.length()").value(2));
            assertThat(active(VOCAB)).isEqualTo(before);
            mvc.perform(delete(ROOT + "/batches/" + id).param("revision", "2").session(admin.session()).with(csrf()))
                .andExpect(status().isNoContent());
            mvc.perform(get(ROOT + "/batches/" + id).session(admin.session())).andExpect(status().isNotFound());
        } finally {
            clean(id);
            db.update("DELETE FROM app_user WHERE id = ?", admin.id());
        }
    }

    private org.springframework.test.web.servlet.ResultActions save(Admin admin, UUID id, int revision,
                                                                    CmsWorkbook workbook, int expected) throws Exception {
        return mvc.perform(put(ROOT + "/batches/" + id).session(admin.session()).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(new CmsService.Save(revision, workbook))))
            .andExpect(status().is(expected));
    }

    private org.springframework.test.web.servlet.ResultActions action(Admin admin, UUID id, String action,
                                                                      Object data, int expected) throws Exception {
        return mvc.perform(post(ROOT + "/batches/" + id + "/" + action).session(admin.session()).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(data))).andExpect(status().is(expected));
    }

    private UUID active(String scope) {
        return db.query("SELECT id FROM content_release WHERE scope_key = ? AND status = 'ACTIVE'",
            (rs, index) -> rs.getObject("id", UUID.class), scope).stream().findFirst().orElse(null);
    }

    private int membership(UUID release) {
        return db.queryForObject("SELECT count(*) FROM release_question WHERE release_id = ?", Integer.class, release);
    }

    private void clean(UUID id) {
        if (id == null) return;
        db.update("""
            UPDATE content_release SET status='RETIRED' WHERE batch_id=?
            """, id);
        db.update("""
            UPDATE content_release previous SET status='ACTIVE'
            FROM content_release removed
            WHERE removed.batch_id=? AND removed.previous_release_id=previous.id
              AND NOT EXISTS (SELECT 1 FROM content_release current WHERE current.scope_key=removed.scope_key AND current.status='ACTIVE')
            """, id);
        db.update("DELETE FROM release_question WHERE release_id IN (SELECT id FROM content_release WHERE batch_id = ?)", id);
        db.update("DELETE FROM content_release WHERE batch_id = ?", id);
        db.update("DELETE FROM cms_question WHERE batch_id = ?", id);
        db.update("DELETE FROM question_item WHERE question_version_id IN (SELECT id FROM question_version WHERE import_batch_id = ?)", id);
        db.update("DELETE FROM question_lesson WHERE question_version_id IN (SELECT id FROM question_version WHERE import_batch_id = ?)", id);
        db.update("DELETE FROM question_version WHERE import_batch_id = ?", id);
        db.update("DELETE FROM lesson_item WHERE lesson_id IN (SELECT id FROM lesson WHERE cms_batch_id = ?)", id);
        db.update("DELETE FROM lesson WHERE cms_batch_id = ?", id);
        db.update("DELETE FROM knowledge_item WHERE external_id LIKE ?", id + ":%");
        db.update("DELETE FROM stimulus_version WHERE external_id LIKE ?", id + ":%");
        db.update("DELETE FROM cms_batch WHERE id = ?", id);
    }

    private record Admin(UUID id, MockHttpSession session) {}

    private Admin account(boolean admin) {
        var token = OidcIdToken.withTokenValue("cms-test-token").issuer("https://accounts.google.com")
            .subject(UUID.randomUUID().toString()).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300)).build();
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_ADMIN"));
        var identity = new DefaultOidcUser(authorities, token);
        var registered = accounts.register(identity);
        if (admin) db.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", registered.id());
        var stamped = new Accounts.SessionIdentity(identity, accounts.find(identity, false).orElseThrow());
        var auth = new OAuth2AuthenticationToken(stamped, authorities, "google");
        var session = new MockHttpSession(context.getServletContext());
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl(auth));
        return new Admin(registered.id(), session);
    }

    private static String read(MvcResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8), path);
    }

    private static MockMultipartFile file(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);
    }

    private static CmsWorkbook fixture(String prefix) {
        var tabs = new LinkedHashMap<String, List<Entry>>();
        CmsWorkbook.schema().forEach((tab, columns) -> tabs.put(tab, List.of()));
        String first = prefix + "-1";
        String second = prefix + "-2";
        String third = prefix + "-3";
        tabs.put("METADATA", metadata("VOCABULARY,GRAMMAR", "true"));
        tabs.put("LESSONS", List.of(row(2, "external_id", "L1", "lesson_no", "91", "title", "CMS lesson")));
        tabs.put("VOCABULARY", List.of(row(2, "external_id", "W1", "lesson_id", "L1", "hanzi", "书", "pinyin", "shū", "meaning_vi", "sách")));
        tabs.put("GRAMMAR", List.of(row(2, "external_id", "G1", "lesson_id", "L1", "pattern", "A 是 B", "meaning_vi", "Giới thiệu")));
        tabs.put("QUESTIONS", List.of(
            row(2, "external_id", first, "lesson_id", "L1", "skill", "VOCABULARY", "type", "SINGLE_CHOICE", "prompt", "Original prompt", "explanation", "Reason"),
            row(3, "external_id", second, "lesson_id", "L1", "skill", "GRAMMAR", "type", "TRUE_FALSE", "prompt", "Grammar prompt", "explanation", "Reason"),
            row(4, "external_id", third, "lesson_id", "L1", "skill", "VOCABULARY", "type", "HANZI_INPUT", "prompt", "Extra prompt", "explanation", "Reason")));
        tabs.put("QUESTION_OPTIONS", List.of(
            row(2, "question_id", first, "role", "options", "id", "a", "text", "Sách"),
            row(3, "question_id", first, "role", "options", "id", "b", "text", "Bút")));
        tabs.put("QUESTION_ANSWERS", List.of(
            row(2, "question_id", first, "answer", "{\"optionId\":\"a\"}"),
            row(3, "question_id", second, "answer", "{\"boolean\":true}"),
            row(4, "question_id", third, "answer", "{\"text\":\"书\"}")));
        tabs.put("QUESTION_KNOWLEDGE", List.of(
            row(2, "question_id", first, "knowledge_id", "W1"), row(3, "question_id", second, "knowledge_id", "G1")));
        return new CmsWorkbook(tabs);
    }

    private static List<Entry> metadata(String skills, String rights) {
        return List.of(row(2, "key", "hsk", "value", "3"), row(3, "key", "skills", "value", skills),
            row(4, "key", "source", "value", "Original examples"), row(5, "key", "license", "value", "Original"),
            row(6, "key", "rights_confirmed", "value", rights));
    }

    private static CmsWorkbook withSheet(CmsWorkbook before, Sheet sheet, List<Entry> rows) {
        var tabs = new LinkedHashMap<>(before.sheets());
        tabs.put(sheet.name(), rows);
        return new CmsWorkbook(tabs);
    }

    private static Entry row(int row, String... cells) {
        var values = new LinkedHashMap<String, String>();
        for (int index = 0; index < cells.length; index += 2) values.put(cells[index], cells[index + 1]);
        return new Entry(row, values);
    }

    private static byte[] xlsx(CmsWorkbook source, boolean addFormula) throws Exception {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            for (var sheet : Sheet.values()) {
                var tab = workbook.createSheet(sheet.name());
                var header = tab.createRow(0);
                for (int col = 0; col < sheet.columns().size(); col++) header.createCell(col).setCellValue(sheet.columns().get(col));
                for (var entry : source.rows(sheet)) {
                    var row = tab.createRow(entry.row() - 1);
                    for (int col = 0; col < sheet.columns().size(); col++) row.createCell(col).setCellValue(entry.get(sheet.columns().get(col)));
                }
            }
            if (addFormula) workbook.getSheet("QUESTIONS").getRow(1).getCell(4).setCellFormula("1+1");
            workbook.write(output);
            return output.toByteArray();
        }
    }
}
