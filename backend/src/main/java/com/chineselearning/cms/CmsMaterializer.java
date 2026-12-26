package com.chineselearning.cms;

import java.util.Map;
import java.util.UUID;

import com.chineselearning.cms.CmsWorkbook.Sheet;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
class CmsMaterializer {
    private final JdbcClient db;
    private final ObjectMapper json;

    CmsMaterializer(JdbcClient db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    void materializeKnowledge(CmsService.Batch batch, CmsValidator.Metadata meta) {
        db.sql("INSERT INTO hsk_level(level_no, name) VALUES (?, ?) ON CONFLICT (level_no) DO NOTHING")
            .param(meta.hsk()).param("HSK " + meta.hsk()).update();
        String source = provenance(batch, meta);
        for (var row : batch.workbook().rows(Sheet.LESSONS)) {
            db.sql("""
                INSERT INTO lesson(level_id, external_id, lesson_no, title, cms_batch_id)
                SELECT id, ?, ?, ?, ? FROM hsk_level WHERE level_no = ?
                """).param(physicalId(batch, row.get("external_id"))).param(Integer.parseInt(row.get("lesson_no")))
                .param(row.get("title")).param(batch.id()).param(meta.hsk()).update();
        }
        for (var sheet : new Sheet[] { Sheet.VOCABULARY, Sheet.GRAMMAR }) {
            for (var row : batch.workbook().rows(sheet)) {
                boolean vocabulary = sheet == Sheet.VOCABULARY;
                UUID item = db.sql("""
                    INSERT INTO knowledge_item(external_id, kind, hanzi, pinyin, meaning_vi, grammar_pattern, metadata)
                    VALUES (?, ?, ?, ?, ?, ?, cast(? AS jsonb)) RETURNING id
                    """).param(physicalId(batch, row.get("external_id"))).param(sheet.name())
                    .param(vocabulary ? row.get("hanzi") : null).param(vocabulary ? row.get("pinyin") : null)
                    .param(row.get("meaning_vi")).param(vocabulary ? null : row.get("pattern")).param(source)
                    .query(UUID.class).single();
                db.sql("""
                    INSERT INTO lesson_item(lesson_id, item_id) SELECT id, ? FROM lesson WHERE external_id = ?
                    """).param(item).param(physicalId(batch, row.get("lesson_id"))).update();
            }
        }
        for (var sheet : new Sheet[] { Sheet.PASSAGES, Sheet.LISTENING_SCRIPTS }) {
            for (var row : batch.workbook().rows(sheet)) {
                db.sql("""
                    INSERT INTO stimulus_version(external_id, version_no, kind, text_content, metadata)
                    VALUES (?, 1, ?, ?, cast(? AS jsonb))
                    """).param(physicalId(batch, row.get("external_id")))
                    .param(sheet == Sheet.PASSAGES ? "READING" : "LISTENING").param(row.get("text")).param(source).update();
            }
        }
    }

    void publishQuestion(CmsService.Batch batch, CmsValidator.Metadata meta, CmsValidator.Question question, UUID release) {
        String logicalId = "cms:HSK" + meta.hsk() + ":" + question.skill() + ":" + question.id();
        db.sql("INSERT INTO question(external_id) VALUES (?) ON CONFLICT (external_id) DO NOTHING").param(logicalId).update();
        UUID questionId = db.sql("SELECT id FROM question WHERE external_id = ? FOR UPDATE").param(logicalId).query(UUID.class).single();
        int revision = db.sql("SELECT coalesce(max(version_no), 0) + 1 FROM question_version WHERE question_id = ?")
            .param(questionId).query(Integer.class).single();
        UUID stimulus = question.row().get("stimulus_id").isEmpty() ? null :
            db.sql("SELECT id FROM stimulus_version WHERE external_id = ? AND version_no = 1")
                .param(physicalId(batch, question.row().get("stimulus_id"))).query(UUID.class).single();
        UUID version = db.sql("""
            INSERT INTO question_version(question_id, version_no, skill, type, prompt, answer_key, explanation,
                stimulus_version_id, import_batch_id, review_status, reviewed_at, reviewed_by, source_metadata)
            SELECT ?, ?, ?, ?, cast(? AS jsonb), cast(? AS jsonb), ?, ?, batch_id, decision, reviewed_at, reviewed_by,
                cast(? AS jsonb)
            FROM cms_review WHERE batch_id = ? AND external_id = ? AND decision = 'APPROVED'
            RETURNING id
            """).param(questionId).param(revision).param(question.skill()).param(question.type().name())
            .param(json.writeValueAsString(question.prompt())).param(json.writeValueAsString(question.answer()))
            .param(question.row().get("explanation")).param(stimulus).param(provenance(batch, meta))
            .param(batch.id()).param(question.id()).query(UUID.class).single();
        db.sql("INSERT INTO question_lesson(question_version_id, lesson_id) SELECT ?, id FROM lesson WHERE external_id = ?")
            .param(version).param(physicalId(batch, question.row().get("lesson_id"))).update();
        for (String key : question.knowledgeIds()) {
            db.sql("INSERT INTO question_item(question_version_id, item_id) SELECT ?, id FROM knowledge_item WHERE external_id = ?")
                .param(version).param(physicalId(batch, key)).update();
        }
        db.sql("INSERT INTO cms_question(batch_id, external_id, question_version_id) VALUES (?, ?, ?)")
            .param(batch.id()).param(question.id()).param(version).update();
        db.sql("INSERT INTO release_question(release_id, question_version_id) VALUES (?, ?)")
            .param(release).param(version).update();
    }

    private String provenance(CmsService.Batch batch, CmsValidator.Metadata meta) {
        return json.writeValueAsString(Map.of("source", meta.source(), "license", meta.license(), "rightsConfirmed", true,
            "batchId", batch.id().toString(), "fileHash", batch.fileHash() == null ? "" : batch.fileHash()));
    }

    private static String physicalId(CmsService.Batch batch, String externalId) {
        return batch.id() + ":" + externalId;
    }
}
