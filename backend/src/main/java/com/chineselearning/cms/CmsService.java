package com.chineselearning.cms;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.chineselearning.cms.CmsWorkbook.Issues;
import com.chineselearning.cms.CmsWorkbook.Sheet;
import com.chineselearning.common.Accounts;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
class CmsService {
    record ListItem(UUID id, String status, int revision, OffsetDateTime createdAt, String source) {}
    record Page(List<ListItem> items, boolean hasNext) {}
    record Review(String decision, String note) {}
    record Release(String scope, UUID id, UUID previous, String status) {}
    record Detail(UUID id, String status, int revision, String fileHash, CmsWorkbook workbook,
                  Map<String, Review> reviews, Set<String> publishedIds, List<Release> releases, boolean current) {}
    record Save(int revision, CmsWorkbook workbook) {}
    record ReviewRequest(int revision, List<String> questionIds, String decision, String note) {}
    record Revision(int revision) {}
    record Batch(UUID id, String status, int revision, String fileHash, CmsWorkbook workbook) {}

    private final JdbcClient db;
    private final ObjectMapper json;
    private final Accounts accounts;
    private final ExcelWorkbook excel;
    private final CmsValidator validator;
    private final CmsMaterializer content;

    CmsService(JdbcClient db, ObjectMapper json, Accounts accounts, ExcelWorkbook excel, CmsValidator validator,
               CmsMaterializer content) {
        this.db = db;
        this.json = json;
        this.accounts = accounts;
        this.excel = excel;
        this.validator = validator;
        this.content = content;
    }

    Page list(int page) {
        if (page < 0 || page > 10000) throw error(HttpStatus.BAD_REQUEST, "CMS_INVALID_PAGE", "Trang không hợp lệ.");
        var rows = db.sql("""
            SELECT id, status, revision, created_at, coalesce((
                SELECT line->'cells'->>'value' FROM jsonb_array_elements(workbook->'sheets'->'METADATA') line
                WHERE line->'cells'->>'key' = 'source' LIMIT 1
            ), '') AS source
            FROM cms_batch ORDER BY created_at DESC, id DESC LIMIT 21 OFFSET ?
            """).param(page * 20).query(ListItem.class).list();
        return new Page(rows.stream().limit(20).toList(), rows.size() > 20);
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Detail get(UUID id) { return detail(load(id)); }

    byte[] template() throws IOException { return excel.template(); }

    List<CmsWorkbook.Issue> validate(CmsWorkbook workbook) {
        var issues = new Issues();
        validator.validate(workbook, issues);
        return issues.all();
    }

    @Transactional
    public Detail create(UUID copyFrom) {
        UUID admin = lockAdmin();
        var workbook = copyFrom == null ? CmsWorkbook.empty() : copy(load(copyFrom).workbook());
        return detail(insert(workbook, null, admin));
    }

    @Transactional
    public Detail upload(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        var issues = new Issues();
        var workbook = excel.parse(file.getOriginalFilename(), bytes, issues);
        if (!issues.hasErrors()) validator.validate(workbook, issues);
        requireValid(issues);
        UUID admin = lockAdmin();
        return detail(insert(workbook, hash(bytes), admin));
    }

    @Transactional
    public Detail save(UUID id, Save input) {
        lockAdmin();
        var batch = checked(id, input.revision());
        requireDraft(batch);
        var issues = new Issues();
        validator.structure(input.workbook(), issues);
        requireValid(issues);
        if (!batch.workbook().equals(input.workbook())) {
            db.sql("UPDATE cms_batch SET workbook = cast(? AS jsonb), revision = revision + 1 WHERE id = ?")
                .param(json.writeValueAsString(input.workbook())).param(id).update();
            db.sql("DELETE FROM cms_review WHERE batch_id = ?").param(id).update();
        }
        return detail(load(id));
    }

    @Transactional
    public void delete(UUID id, int revision) {
        lockAdmin();
        requireDraft(checked(id, revision));
        db.sql("DELETE FROM cms_batch WHERE id = ?").param(id).update();
    }

    @Transactional
    public Detail review(UUID id, ReviewRequest input) {
        UUID admin = lockAdmin();
        var batch = checked(id, input.revision());
        requireOpen(batch);
        if ("PUBLISHED".equals(batch.status())) requireCurrent(id);
        var validated = requireValid(batch.workbook());
        var questionIds = input.questionIds();
        String note = input.note() == null ? "" : input.note().strip();
        if (questionIds == null || questionIds.isEmpty() || questionIds.size() > CmsWorkbook.MAX_ROWS
            || questionIds.stream().anyMatch(key -> !validated.questions().containsKey(key))
            || input.decision() == null || !List.of("APPROVED", "REJECTED").contains(input.decision())
            || note.length() > 2000 || note.indexOf(0) >= 0) {
            throw error(HttpStatus.BAD_REQUEST, "CMS_INVALID_REVIEW", "Chọn câu hỏi và quyết định duyệt hợp lệ.");
        }
        var published = publishedIds(id);
        if (questionIds.stream().anyMatch(published::contains)) {
            throw error(HttpStatus.CONFLICT, "CMS_IMMUTABLE_QUESTION", "Câu đã xuất bản phải được sửa trong lô mới.");
        }
        for (String key : questionIds.stream().distinct().toList()) {
            db.sql("""
                INSERT INTO cms_review(batch_id, external_id, decision, reviewed_by, note)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (batch_id, external_id) DO UPDATE SET decision = excluded.decision,
                    reviewed_by = excluded.reviewed_by, note = excluded.note, reviewed_at = now()
                """).param(id).param(key).param(input.decision()).param(admin).param(note).update();
        }
        bump(id);
        return detail(load(id));
    }

    @Transactional
    public Detail publish(UUID id, int revision) {
        lockAdmin();
        var batch = checked(id, revision);
        requireOpen(batch);
        var validated = requireValid(batch.workbook());
        if (!validated.metadata().rightsConfirmed()) {
            throw error(HttpStatus.CONFLICT, "CMS_RIGHTS_REQUIRED", "Cần xác nhận quyền sử dụng nội dung trước khi xuất bản.");
        }
        var published = publishedIds(id);
        var approved = reviews(id);
        var selected = validated.questions().values().stream()
            .filter(question -> !published.contains(question.id()))
            .filter(question -> approved.containsKey(question.id()) && "APPROVED".equals(approved.get(question.id()).decision()))
            .toList();

        boolean first = "DRAFT".equals(batch.status());
        var releases = first ? List.<Release>of() : requireCurrent(id);
        if (selected.isEmpty()) {
            throw error(HttpStatus.CONFLICT, "CMS_NO_APPROVED_QUESTIONS", "Chưa có câu đã duyệt để xuất bản.");
        }
        if (first) {
            content.materializeKnowledge(batch, validated.metadata());
            releases = replaceScopes(id, validated.metadata());
        }
        var active = new LinkedHashMap<String, UUID>();
        for (var release : releases) active.put(release.scope(), release.id());
        for (var question : selected) {
            var release = active.get(scope(validated.metadata().hsk(), question.skill()));
            content.publishQuestion(batch, validated.metadata(), question, release);
        }
        db.sql("UPDATE cms_batch SET status = 'PUBLISHED', revision = revision + 1 WHERE id = ?")
            .param(id).update();
        return detail(load(id));
    }

    @Transactional
    public Detail rollback(UUID id, int revision) {
        lockAdmin();
        var batch = checked(id, revision);
        if (!"PUBLISHED".equals(batch.status())) {
            throw error(HttpStatus.CONFLICT, "CMS_ROLLBACK_STATE", "Chỉ hoàn tác lô đã xuất bản.");
        }
        var releases = requireCurrent(id);
        for (var release : releases) {
            db.sql("UPDATE content_release SET status = 'RETIRED' WHERE id = ?").param(release.id()).update();
            if (release.previous() != null) {
                db.sql("UPDATE content_release SET status = 'ACTIVE' WHERE id = ?").param(release.previous()).update();
            }
        }
        db.sql("UPDATE cms_batch SET status = 'ROLLED_BACK', revision = revision + 1 WHERE id = ?")
            .param(id).update();
        return detail(load(id));
    }

    private List<Release> replaceScopes(UUID id, CmsValidator.Metadata metadata) {
        for (String skill : metadata.skills().stream().sorted().toList()) {
            String scope = scope(metadata.hsk(), skill);
            var previous = db.sql("SELECT id FROM content_release WHERE scope_key = ? AND status = 'ACTIVE' FOR UPDATE")
                .param(scope).query(UUID.class).optional().orElse(null);
            if (previous != null) db.sql("UPDATE content_release SET status = 'RETIRED' WHERE id = ?").param(previous).update();
            db.sql("INSERT INTO content_release(scope_key, batch_id, previous_release_id, status) VALUES (?, ?, ?, 'ACTIVE')")
                .param(scope).param(id).param(previous).update();
        }
        return releases(id);
    }

    private List<Release> requireCurrent(UUID id) {
        var releases = releases(id);
        var conflicts = releases.stream().filter(release -> !"ACTIVE".equals(release.status())).map(Release::scope).toList();
        if (releases.isEmpty() || !conflicts.isEmpty()) {
            var failure = error(HttpStatus.CONFLICT, "CMS_SCOPE_OVERLAP",
                "Một hoặc nhiều phạm vi đã thay đổi sau khi xuất bản lô này.");
            failure.getBody().setProperty("scopes", conflicts);
            throw failure;
        }
        return releases;
    }

    private static String scope(int hsk, String skill) { return "HSK" + hsk + ":" + skill; }

    private Batch insert(CmsWorkbook workbook, String hash, UUID admin) {
        UUID id = db.sql("INSERT INTO cms_batch(workbook, file_hash, created_by) VALUES (cast(? AS jsonb), ?, ?) RETURNING id")
            .param(json.writeValueAsString(workbook)).param(hash).param(admin).query(UUID.class).single();
        return load(id);
    }

    private Batch load(UUID id) {
        return db.sql("SELECT id, status, revision, file_hash, workbook::text AS workbook FROM cms_batch WHERE id = ?")
            .param(id).query((rs, row) -> new Batch(rs.getObject("id", UUID.class), rs.getString("status"),
                rs.getInt("revision"), rs.getString("file_hash"), json.readValue(rs.getString("workbook"), CmsWorkbook.class)))
            .optional().orElseThrow(() -> error(HttpStatus.NOT_FOUND, "CMS_BATCH_NOT_FOUND", "Không tìm thấy lô nội dung."));
    }

    private Batch checked(UUID id, int revision) {
        var batch = load(id);
        if (batch.revision() != revision) throw error(HttpStatus.CONFLICT, "CMS_STALE_REVISION", "Lô đã thay đổi. Hãy tải lại.");
        return batch;
    }

    private Map<String, Review> reviews(UUID id) {
        var reviews = new LinkedHashMap<String, Review>();
        db.sql("SELECT external_id, decision, note FROM cms_review WHERE batch_id = ? ORDER BY external_id")
            .param(id).query((rs, row) -> Map.entry(rs.getString("external_id"), new Review(rs.getString("decision"), rs.getString("note"))))
            .list().forEach(entry -> reviews.put(entry.getKey(), entry.getValue()));
        return reviews;
    }

    private Set<String> publishedIds(UUID id) {
        return Set.copyOf(db.sql("SELECT external_id FROM cms_question WHERE batch_id = ?").param(id).query(String.class).list());
    }

    private List<Release> releases(UUID id) {
        return db.sql("SELECT scope_key AS scope, id, previous_release_id AS previous, status FROM content_release WHERE batch_id = ? ORDER BY scope_key")
            .param(id).query(Release.class).list();
    }

    private Detail detail(Batch batch) {
        var releases = releases(batch.id());
        return new Detail(batch.id(), batch.status(), batch.revision(), batch.fileHash(), batch.workbook(),
            reviews(batch.id()), publishedIds(batch.id()), releases,
            !releases.isEmpty() && releases.stream().allMatch(release -> "ACTIVE".equals(release.status())));
    }

    private UUID lockAdmin() {
        var user = accounts.current(true).filter(account -> "ADMIN".equals(account.role()))
            .orElseThrow(() -> error(HttpStatus.FORBIDDEN, "CMS_ADMIN_REQUIRED", "Cần quyền quản trị nội dung."));
        db.sql("SELECT id FROM cms_write_lock WHERE id = 1 FOR UPDATE").query(Integer.class).single();
        return user.id();
    }

    private static CmsWorkbook copy(CmsWorkbook workbook) {
        var sheets = new LinkedHashMap<>(workbook.sheets());
        sheets.computeIfPresent(Sheet.METADATA.name(), (key, rows) -> rows.stream().map(row ->
            Objects.equals(row.get("key"), "rights_confirmed")
                ? new CmsWorkbook.Entry(row.row(), Map.of("key", "rights_confirmed", "value", "false")) : row).toList());
        return new CmsWorkbook(sheets);
    }

    private void bump(UUID id) {
        db.sql("UPDATE cms_batch SET revision = revision + 1 WHERE id = ?").param(id).update();
    }

    private static void requireOpen(Batch batch) {
        if ("ROLLED_BACK".equals(batch.status())) {
            throw error(HttpStatus.CONFLICT, "CMS_ROLLED_BACK", "Hãy sao chép lô để tạo bản nháp mới.");
        }
    }

    private static void requireDraft(Batch batch) {
        if (!"DRAFT".equals(batch.status())) {
            throw error(HttpStatus.CONFLICT, "CMS_IMMUTABLE_BATCH", "Chỉ được thay đổi nội dung bản nháp.");
        }
    }

    private CmsValidator.Validated requireValid(CmsWorkbook workbook) {
        var issues = new Issues();
        var validated = validator.validate(workbook, issues);
        requireValid(issues);
        return validated;
    }

    private static void requireValid(Issues issues) {
        if (!issues.hasErrors()) return;
        var failure = error(HttpStatus.UNPROCESSABLE_CONTENT, "CMS_VALIDATION_FAILED", "Workbook có lỗi. Kiểm tra báo cáo theo ô.");
        failure.getBody().setProperty("issues", issues.all());
        throw failure;
    }

    private static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    static ErrorResponseException error(HttpStatus status, String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return new ErrorResponseException(status, problem, null);
    }
}
