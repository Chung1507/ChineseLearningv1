-- The pivotal construction 请 + 人 + V is taught under H2-10.
DELETE FROM question_item link
USING question_version version, question, knowledge_item item
WHERE link.question_version_id = version.id
  AND version.question_id = question.id
  AND question.external_id = 'hsk3-practice-H2-12-grammar'
  AND item.id = link.item_id
  AND item.external_id = 'hsk3-grammar-2-25';

WITH new_question AS (
    INSERT INTO question (external_id)
    VALUES ('hsk3-practice-card-hsk3-grammar-2-25')
    RETURNING id
), new_version AS (
    INSERT INTO question_version (
        question_id, version_no, skill, type, prompt, answer_key, explanation, review_status, source_metadata
    )
    SELECT id, 1, 'GRAMMAR', 'SINGLE_CHOICE',
        '{"text":"下雨了，老师让我们___教室里等。","options":[{"id":"a","text":"在"},{"id":"b","text":"已经"}]}'::jsonb,
        '{"optionId":"a"}'::jsonb,
        'Trong 让我们在教室里等, 我们 là người được yêu cầu và cũng là chủ thể của 等.',
        'APPROVED', '{"source":"ChineseLearning original exercises","lessonKey":"H2-10"}'::jsonb
    FROM new_question
    RETURNING id
)
INSERT INTO question_item (question_version_id, item_id)
SELECT new_version.id, item.id
FROM new_version
CROSS JOIN knowledge_item item
WHERE item.external_id = 'hsk3-grammar-2-25';

DO $$
BEGIN
    PERFORM attach_hsk_practice_release(id)
    FROM content_release
    WHERE scope_key = 'HSK2:GRAMMAR' AND status = 'ACTIVE' AND batch_id IS NOT NULL;
END;
$$;
