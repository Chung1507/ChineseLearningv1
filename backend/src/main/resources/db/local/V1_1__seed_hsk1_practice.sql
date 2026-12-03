-- Original practice content; lesson numbers are local to this sample dataset.
INSERT INTO hsk_level (level_no, name) VALUES (1, 'HSK 1');

INSERT INTO lesson (level_id, external_id, lesson_no, title)
SELECT hsk.id, sample.external_id, sample.lesson_no, sample.title
FROM hsk_level hsk
CROSS JOIN (VALUES
    ('sample-hsk1-people', 1, 'Gọi tên người'),
    ('sample-hsk1-drinks', 2, 'Đồ uống quen thuộc')
) AS sample (external_id, lesson_no, title)
WHERE hsk.level_no = 1;

CREATE TEMP TABLE sample_vocabulary (
    lesson_external_id text NOT NULL,
    item_external_id text PRIMARY KEY,
    option_id text NOT NULL,
    hanzi text NOT NULL,
    pinyin text NOT NULL,
    meaning_vi text NOT NULL
) ON COMMIT DROP;

INSERT INTO sample_vocabulary VALUES
    ('sample-hsk1-people', 'sample-hsk1-student', 'a', '学生', 'xuéshēng', 'học sinh'),
    ('sample-hsk1-people', 'sample-hsk1-teacher', 'b', '老师', 'lǎoshī', 'giáo viên'),
    ('sample-hsk1-people', 'sample-hsk1-friend', 'c', '朋友', 'péngyou', 'bạn bè'),
    ('sample-hsk1-people', 'sample-hsk1-doctor', 'd', '医生', 'yīshēng', 'bác sĩ'),
    ('sample-hsk1-drinks', 'sample-hsk1-water',  'a', '水', 'shuǐ', 'nước'),
    ('sample-hsk1-drinks', 'sample-hsk1-tea',    'b', '茶', 'chá', 'trà'),
    ('sample-hsk1-drinks', 'sample-hsk1-coffee', 'c', '咖啡', 'kāfēi', 'cà phê'),
    ('sample-hsk1-drinks', 'sample-hsk1-milk',   'd', '牛奶', 'niúnǎi', 'sữa bò');

INSERT INTO knowledge_item (external_id, kind, hanzi, pinyin, meaning_vi)
SELECT item_external_id, 'VOCABULARY', hanzi, pinyin, meaning_vi
FROM sample_vocabulary;

INSERT INTO lesson_item (lesson_id, item_id)
SELECT lesson.id, item.id
FROM sample_vocabulary sample
JOIN lesson ON lesson.external_id = sample.lesson_external_id
JOIN knowledge_item item ON item.external_id = sample.item_external_id;

CREATE TEMP TABLE sample_question (
    external_id text PRIMARY KEY,
    item_external_id text NOT NULL,
    type text NOT NULL,
    prompt jsonb NOT NULL,
    answer_key jsonb NOT NULL,
    explanation text NOT NULL
) ON COMMIT DROP;

WITH lesson_options AS (
    SELECT lesson_external_id,
           jsonb_agg(jsonb_build_object('id', option_id, 'text', meaning_vi) ORDER BY option_id) AS options
    FROM sample_vocabulary
    GROUP BY lesson_external_id
)
INSERT INTO sample_question
SELECT sample.item_external_id || '-' || contract.suffix,
       sample.item_external_id,
       contract.type,
       contract.prompt,
       contract.answer_key,
       format('%s (%s) nghĩa là %s.', sample.hanzi, sample.pinyin, sample.meaning_vi)
FROM sample_vocabulary sample
JOIN lesson_options USING (lesson_external_id)
CROSS JOIN LATERAL (VALUES
    ('meaning', 'SINGLE_CHOICE',
        jsonb_build_object('text', format('Chọn nghĩa của %s.', sample.hanzi), 'options', lesson_options.options),
        jsonb_build_object('optionId', sample.option_id)),
    ('hanzi', 'HANZI_INPUT',
        jsonb_build_object('text', format('Viết từ tiếng Trung có nghĩa là “%s” (%s).', sample.meaning_vi, sample.pinyin)),
        jsonb_build_object('text', sample.hanzi)),
    ('pinyin', 'PINYIN_INPUT',
        jsonb_build_object('text', format('Nhập pinyin của %s, gồm cả thanh điệu.', sample.hanzi)),
        jsonb_build_object('text', sample.pinyin))
) AS contract (suffix, type, prompt, answer_key);

INSERT INTO question (external_id)
SELECT external_id FROM sample_question;

INSERT INTO question_version (
    question_id, version_no, skill, type, prompt, answer_key, explanation,
    review_status, reviewed_at, source_metadata
)
SELECT question.id, 1, 'VOCABULARY', sample.type, sample.prompt, sample.answer_key, sample.explanation,
       'APPROVED', now(), '{"source":"original-local-sample"}'
FROM sample_question sample
JOIN question USING (external_id);

INSERT INTO question_item (question_version_id, item_id)
SELECT version.id, item.id
FROM sample_question sample
JOIN question USING (external_id)
JOIN question_version version ON version.question_id = question.id AND version.version_no = 1
JOIN knowledge_item item ON item.external_id = sample.item_external_id;

INSERT INTO question_lesson (question_version_id, lesson_id)
SELECT version.id, lesson.id
FROM sample_question sample
JOIN sample_vocabulary vocabulary USING (item_external_id)
JOIN lesson ON lesson.external_id = vocabulary.lesson_external_id
JOIN question ON question.external_id = sample.external_id
JOIN question_version version ON version.question_id = question.id AND version.version_no = 1;

WITH sample_release AS (
    INSERT INTO content_release (scope_key, status)
    VALUES ('HSK1:VOCABULARY', 'ACTIVE')
    RETURNING id
)
INSERT INTO release_question (release_id, question_version_id)
SELECT sample_release.id, version.id
FROM sample_release
CROSS JOIN sample_question sample
JOIN question USING (external_id)
JOIN question_version version ON version.question_id = question.id AND version.version_no = 1;
