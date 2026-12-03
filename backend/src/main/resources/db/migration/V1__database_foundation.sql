CREATE TABLE hsk_level (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    level_no smallint NOT NULL UNIQUE CHECK (level_no BETWEEN 1 AND 3),
    name text NOT NULL
);

CREATE TABLE lesson (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    level_id uuid NOT NULL REFERENCES hsk_level (id),
    external_id text NOT NULL UNIQUE,
    lesson_no integer NOT NULL CHECK (lesson_no > 0),
    title text NOT NULL,
    UNIQUE (level_id, lesson_no)
);

CREATE TABLE knowledge_item (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    external_id text NOT NULL UNIQUE,
    kind text NOT NULL CHECK (kind IN ('VOCABULARY', 'GRAMMAR')),
    hanzi text,
    pinyin text,
    meaning_vi text NOT NULL,
    grammar_pattern text,
    metadata jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(metadata) = 'object'),
    active boolean NOT NULL DEFAULT true,
    CHECK ((kind = 'VOCABULARY' AND hanzi IS NOT NULL AND pinyin IS NOT NULL)
        OR (kind = 'GRAMMAR' AND grammar_pattern IS NOT NULL))
);

CREATE TABLE lesson_item (
    lesson_id uuid NOT NULL REFERENCES lesson (id),
    item_id uuid NOT NULL REFERENCES knowledge_item (id),
    PRIMARY KEY (lesson_id, item_id)
);

CREATE TABLE question (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    external_id text NOT NULL UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE stimulus_version (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    external_id text NOT NULL,
    version_no integer NOT NULL CHECK (version_no > 0),
    kind text NOT NULL CHECK (kind IN ('LISTENING', 'READING')),
    text_content text NOT NULL,
    metadata jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(metadata) = 'object'),
    UNIQUE (external_id, version_no)
);

CREATE TABLE app_user (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    issuer text NOT NULL,
    google_sub text NOT NULL,
    email text,
    display_name text,
    role text NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'LOCKED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (issuer, google_sub)
);

CREATE TABLE guest_session (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    token_hash text NOT NULL UNIQUE,
    last_active_at timestamptz NOT NULL DEFAULT now(),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE question_version (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id uuid NOT NULL REFERENCES question (id),
    version_no integer NOT NULL CHECK (version_no > 0),
    skill text NOT NULL CHECK (skill IN ('VOCABULARY', 'LISTENING', 'WRITING', 'GRAMMAR', 'READING')),
    type text NOT NULL CHECK (type IN (
        'SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'TRUE_FALSE', 'HANZI_INPUT', 'PINYIN_INPUT',
        'FILL_IN_BLANK', 'MATCHING', 'WORD_ORDER', 'HANDWRITING', 'TRANSLATION'
    )),
    prompt jsonb NOT NULL CHECK (jsonb_typeof(prompt) = 'object'),
    answer_key jsonb NOT NULL,
    explanation text NOT NULL,
    stimulus_version_id uuid REFERENCES stimulus_version (id),
    import_batch_id uuid,
    review_status text NOT NULL DEFAULT 'DRAFT' CHECK (review_status IN ('DRAFT', 'APPROVED', 'REJECTED')),
    reviewed_at timestamptz,
    reviewed_by uuid,
    source_metadata jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(source_metadata) = 'object'),
    schema_version integer NOT NULL DEFAULT 1 CHECK (schema_version > 0),
    UNIQUE (question_id, version_no)
);

CREATE TABLE question_item (
    question_version_id uuid NOT NULL REFERENCES question_version (id),
    item_id uuid NOT NULL REFERENCES knowledge_item (id),
    PRIMARY KEY (question_version_id, item_id)
);

CREATE TABLE question_lesson (
    question_version_id uuid NOT NULL REFERENCES question_version (id),
    lesson_id uuid NOT NULL REFERENCES lesson (id),
    PRIMARY KEY (question_version_id, lesson_id)
);

CREATE TABLE attempt (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid REFERENCES app_user (id),
    guest_session_id uuid REFERENCES guest_session (id),
    mode text NOT NULL CHECK (mode IN ('PRACTICE', 'TEST')),
    status text NOT NULL DEFAULT 'IN_PROGRESS' CHECK (status IN ('IN_PROGRESS', 'SUBMITTED', 'EXPIRED', 'CANCELLED')),
    config_snapshot jsonb NOT NULL CHECK (jsonb_typeof(config_snapshot) = 'object'),
    started_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz,
    finished_at timestamptz,
    last_active_at timestamptz NOT NULL DEFAULT now(),
    earned_score numeric(10,4),
    max_score numeric(10,4) NOT NULL CHECK (max_score > 0),
    CONSTRAINT attempt_has_one_owner CHECK ((user_id IS NULL) <> (guest_session_id IS NULL)),
    CONSTRAINT attempt_score_in_range CHECK (earned_score BETWEEN 0 AND max_score)
);

CREATE TABLE attempt_question (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    attempt_id uuid NOT NULL REFERENCES attempt (id) ON DELETE CASCADE,
    question_version_id uuid NOT NULL REFERENCES question_version (id) ON DELETE RESTRICT,
    position integer NOT NULL CHECK (position > 0),
    max_score numeric(10,4) NOT NULL CHECK (max_score > 0),
    flagged boolean NOT NULL DEFAULT false,
    context_snapshot jsonb NOT NULL CHECK (jsonb_typeof(context_snapshot) = 'object'),
    UNIQUE (attempt_id, position),
    UNIQUE (attempt_id, question_version_id)
);

CREATE TABLE attempt_answer (
    attempt_question_id uuid PRIMARY KEY REFERENCES attempt_question (id) ON DELETE CASCADE,
    answer_data jsonb NOT NULL,
    revision integer NOT NULL CHECK (revision > 0),
    saved_at timestamptz NOT NULL DEFAULT now(),
    confirmed_at timestamptz,
    earned_score numeric(10,4) CHECK (earned_score >= 0),
    grading_status text CHECK (grading_status IN ('CORRECT', 'PARTIALLY_CORRECT', 'INCORRECT', 'UNANSWERED'))
);

CREATE TABLE content_release (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    scope_key text NOT NULL,
    batch_id uuid,
    previous_release_id uuid REFERENCES content_release (id),
    status text NOT NULL CHECK (status IN ('ACTIVE', 'RETIRED')),
    published_at timestamptz NOT NULL DEFAULT now(),
    CHECK (previous_release_id <> id)
);

CREATE TABLE release_question (
    release_id uuid NOT NULL REFERENCES content_release (id),
    question_version_id uuid NOT NULL REFERENCES question_version (id),
    PRIMARY KEY (release_id, question_version_id)
);

-- UNIQUE (level_id, lesson_no) also covers lookups by lesson.level_id.
CREATE INDEX lesson_item_item_idx ON lesson_item (item_id);
CREATE INDEX question_lesson_lesson_idx ON question_lesson (lesson_id);
CREATE INDEX question_item_item_idx ON question_item (item_id);
CREATE INDEX question_version_skill_type_idx ON question_version (skill, type);
CREATE INDEX attempt_user_status_finished_idx ON attempt (user_id, status, finished_at);
CREATE INDEX attempt_guest_status_idx ON attempt (guest_session_id, status);
CREATE INDEX attempt_status_last_active_idx ON attempt (status, last_active_at);
CREATE INDEX attempt_status_expires_idx ON attempt (status, expires_at);
CREATE INDEX attempt_question_version_idx ON attempt_question (question_version_id);
CREATE INDEX release_question_version_idx ON release_question (question_version_id);

CREATE UNIQUE INDEX attempt_one_active_per_guest_idx ON attempt (guest_session_id)
    WHERE guest_session_id IS NOT NULL AND status = 'IN_PROGRESS';
CREATE UNIQUE INDEX content_release_one_active_per_scope_idx ON content_release (scope_key)
    WHERE status = 'ACTIVE';
