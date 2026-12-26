CREATE TABLE cms_write_lock (
    id integer PRIMARY KEY CHECK (id = 1)
);
INSERT INTO cms_write_lock (id) VALUES (1);

CREATE TABLE cms_batch (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    workbook jsonb NOT NULL CHECK (jsonb_typeof(workbook) = 'object'),
    status text NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'PUBLISHED', 'ROLLED_BACK')),
    file_hash text,
    created_by uuid REFERENCES app_user(id) ON DELETE SET NULL,
    revision integer NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE cms_review (
    batch_id uuid NOT NULL REFERENCES cms_batch(id) ON DELETE CASCADE,
    external_id text NOT NULL,
    decision text NOT NULL CHECK (decision IN ('APPROVED', 'REJECTED')),
    reviewed_by uuid REFERENCES app_user(id) ON DELETE SET NULL,
    reviewed_at timestamptz NOT NULL DEFAULT now(),
    note text NOT NULL DEFAULT '',
    PRIMARY KEY (batch_id, external_id)
);

CREATE TABLE cms_question (
    batch_id uuid NOT NULL REFERENCES cms_batch(id),
    external_id text NOT NULL,
    question_version_id uuid NOT NULL UNIQUE REFERENCES question_version(id),
    PRIMARY KEY (batch_id, external_id)
);

ALTER TABLE lesson ADD COLUMN cms_batch_id uuid REFERENCES cms_batch(id);
ALTER TABLE lesson DROP CONSTRAINT lesson_level_id_lesson_no_key;
CREATE UNIQUE INDEX lesson_legacy_number_idx ON lesson(level_id, lesson_no) WHERE cms_batch_id IS NULL;
CREATE UNIQUE INDEX lesson_cms_number_idx ON lesson(cms_batch_id, lesson_no) WHERE cms_batch_id IS NOT NULL;
CREATE INDEX lesson_level_number_idx ON lesson(level_id, lesson_no);
CREATE UNIQUE INDEX cms_release_per_scope_idx ON content_release(batch_id, scope_key) WHERE batch_id IS NOT NULL;
CREATE INDEX cms_batch_created_idx ON cms_batch(created_at DESC, id);
ALTER TABLE question_version ADD CONSTRAINT question_cms_batch_fk FOREIGN KEY (import_batch_id) REFERENCES cms_batch(id);
ALTER TABLE question_version ADD CONSTRAINT question_reviewer_fk FOREIGN KEY (reviewed_by) REFERENCES app_user(id) ON DELETE SET NULL;

CREATE VIEW public_lesson AS
SELECT lesson.* FROM lesson
WHERE cms_batch_id IS NULL OR EXISTS (
    SELECT 1 FROM content_release release
    JOIN release_question member ON member.release_id = release.id
    JOIN question_lesson link ON link.question_version_id = member.question_version_id
    WHERE release.batch_id = lesson.cms_batch_id AND release.status = 'ACTIVE' AND link.lesson_id = lesson.id
);
