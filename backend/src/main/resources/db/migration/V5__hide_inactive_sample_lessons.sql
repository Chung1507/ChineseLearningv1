CREATE OR REPLACE VIEW public_lesson AS
SELECT lesson.*
FROM lesson
WHERE (
    lesson.cms_batch_id IS NULL
    AND lesson.external_id NOT IN ('sample-hsk1-people', 'sample-hsk1-drinks', 'LOCAL-ADVANCED-1')
) OR EXISTS (
    SELECT 1
    FROM question_lesson link
    JOIN release_question member ON member.question_version_id = link.question_version_id
    JOIN content_release release ON release.id = member.release_id
    WHERE link.lesson_id = lesson.id
      AND release.status = 'ACTIVE'
      AND release.batch_id IS NOT DISTINCT FROM lesson.cms_batch_id
);
