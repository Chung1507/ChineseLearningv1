-- Original examples for local development.
INSERT INTO lesson (id, level_id, external_id, lesson_no, title)
SELECT 'c3010000-0000-4000-8000-000000000001', id, 'LOCAL-ADVANCED-1', 90, 'Luyện tập mở rộng'
FROM hsk_level WHERE level_no = 1;

INSERT INTO knowledge_item (id, external_id, kind, meaning_vi, grammar_pattern)
VALUES ('c3010000-0000-4000-8000-000000000002', 'LOCAL-ADVANCED-SHI', 'GRAMMAR', 'Câu giới thiệu', 'A 是 B');

INSERT INTO lesson_item VALUES ('c3010000-0000-4000-8000-000000000001', 'c3010000-0000-4000-8000-000000000002');

INSERT INTO stimulus_version (id, external_id, version_no, kind, text_content) VALUES
('c3010000-0000-4000-8000-000000000003', 'LOCAL-ADVANCED-AUDIO', 1, 'LISTENING', '我叫李明。我是学生。'),
('c3010000-0000-4000-8000-000000000004', 'LOCAL-ADVANCED-READING', 1, 'READING', '小林有一个弟弟。今天他们一起去学校。弟弟带了两本书。');

INSERT INTO question (id, external_id)
SELECT ('c3011000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid, 'LOCAL-ADVANCED-Q' || n
FROM generate_series(1, 9) AS n;

WITH data (n, skill, type, prompt, answer, explanation, stimulus) AS (VALUES
(1, 'VOCABULARY', 'MULTIPLE_CHOICE',
'{"text":"Chọn các từ chỉ người.","options":[{"id":"a","text":"老师"},{"id":"b","text":"学校"},{"id":"c","text":"学生"}]}',
'{"optionIds":["a","c"]}', '老师 và 学生 đều chỉ người.', NULL),
(2, 'GRAMMAR', 'FILL_IN_BLANK',
'{"text":"Hoàn thành phần giới thiệu.","blanks":[{"id":"first","text":"我 ___ 学生。"},{"id":"second","text":"我 ___ 李明。"}]}',
'{"map":{"first":"是","second":"叫"}}', 'Dùng 是 trước danh từ chỉ vai trò và 叫 trước tên.', NULL),
(3, 'GRAMMAR', 'WORD_ORDER',
'{"text":"Sắp xếp thành câu giới thiệu một học sinh.","tokens":[{"id":"student","text":"学生"},{"id":"i","text":"我"},{"id":"am","text":"是"}]}',
'{"tokenIds":["i","am","student"]}', 'Trật tự cơ bản là chủ ngữ, 是, danh từ.', NULL),
(4, 'VOCABULARY', 'MATCHING',
'{"text":"Ghép từ với nghĩa.","left":[{"id":"book","text":"书"},{"id":"school","text":"学校"}],"right":[{"id":"r1","text":"trường học"},{"id":"r2","text":"sách"}]}',
'{"map":{"book":"r2","school":"r1"}}', '书 là sách và 学校 là trường học.', NULL),
(5, 'WRITING', 'HANDWRITING',
'{"text":"Viết chữ bằng một nét từ trái qua phải.","target":"一"}',
'{"strokes":[[[0.18,0.52],[0.50,0.49],[0.82,0.46]]]}', 'Nét ngang đi từ trái sang phải.', NULL),
(6, 'WRITING', 'TRANSLATION',
'{"text":"Dịch sang tiếng Việt: 我是学生。 Dùng đại từ tôi."}',
'{"text":"Tôi là học sinh"}', '学生 có nghĩa là học sinh.', NULL),
(7, 'READING', 'TRUE_FALSE',
'{"text":"Em trai của Tiểu Lâm mang theo hai cuốn sách."}',
'{"boolean":true}', '两本书 là hai cuốn sách.', 'c3010000-0000-4000-8000-000000000004'),
(8, 'READING', 'SINGLE_CHOICE',
'{"text":"Hai anh em đi đâu?","options":[{"id":"a","text":"Trường học"},{"id":"b","text":"Nhà sách"}]}',
'{"optionId":"a"}', '去学校 nghĩa là đi đến trường.', 'c3010000-0000-4000-8000-000000000004'),
(9, 'LISTENING', 'SINGLE_CHOICE',
'{"text":"Người nói là ai?","options":[{"id":"a","text":"Học sinh"},{"id":"b","text":"Giáo viên"}]}',
'{"optionId":"a"}', 'Người nói tự giới thiệu là học sinh.', 'c3010000-0000-4000-8000-000000000003')
)
INSERT INTO question_version (id, question_id, version_no, skill, type, prompt, answer_key, explanation, review_status, stimulus_version_id)
SELECT ('c3012000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid,
       ('c3011000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid,
       1, skill, type, prompt::jsonb, answer::jsonb, explanation, 'APPROVED', stimulus::uuid
FROM data;

INSERT INTO question_lesson
SELECT id, 'c3010000-0000-4000-8000-000000000001' FROM question_version WHERE id::text LIKE 'c3012000-%';

INSERT INTO question_item
SELECT id, 'c3010000-0000-4000-8000-000000000002' FROM question_version
WHERE id::text LIKE 'c3012000-%' AND skill = 'GRAMMAR';

INSERT INTO content_release (scope_key, status)
SELECT 'HSK1:' || skill, 'ACTIVE'
FROM (VALUES ('VOCABULARY'), ('GRAMMAR'), ('WRITING'), ('READING'), ('LISTENING')) AS skills(skill)
WHERE NOT EXISTS (SELECT 1 FROM content_release WHERE status = 'ACTIVE' AND scope_key = 'HSK1:' || skill);

INSERT INTO release_question (release_id, question_version_id)
SELECT release.id, question.id FROM question_version question JOIN content_release release
  ON release.scope_key = 'HSK1:' || question.skill AND release.status = 'ACTIVE'
WHERE question.id::text LIKE 'c3012000-%';
