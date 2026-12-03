# ChineseLearning — Database Design v1.0

PostgreSQL đề xuất. Thiết kế logic, không phải migration đã kiểm thử. Chỉ tạo bảng cần cho milestone hiện tại; Flyway mở rộng dần. UUID PK, timestamptz UTC, numeric(10,4) cho điểm, JSONB cho payload đa hình; FK và CHECK cho dữ liệu quan trọng. Không dùng JPA ddl-auto update ở production.

```mermaid
erDiagram
 HSK_LEVEL ||--o{ LESSON : contains
 LESSON ||--o{ LESSON_ITEM : maps
 KNOWLEDGE_ITEM ||--o{ LESSON_ITEM : maps
 QUESTION ||--o{ QUESTION_VERSION : versions
 QUESTION_VERSION ||--o{ QUESTION_ITEM : tests
 KNOWLEDGE_ITEM ||--o{ QUESTION_ITEM : maps
 QUESTION_VERSION ||--o{ QUESTION_LESSON : scopes
 LESSON ||--o{ QUESTION_LESSON : maps
 STIMULUS_VERSION o|--o{ QUESTION_VERSION : supports
 APP_USER o|--o{ ATTEMPT : owns
 GUEST_SESSION o|--o{ ATTEMPT : owns
 ATTEMPT ||--|{ ATTEMPT_QUESTION : contains
 QUESTION_VERSION ||--o{ ATTEMPT_QUESTION : frozen
 ATTEMPT_QUESTION ||--o| ATTEMPT_ANSWER : answered
 ATTEMPT ||--o{ ATTEMPT_AUDIO : counts
 STIMULUS_VERSION ||--o{ ATTEMPT_AUDIO : audio
 CONTENT_RELEASE ||--o{ RELEASE_QUESTION : includes
 QUESTION_VERSION ||--o{ RELEASE_QUESTION : published
 IMPORT_BATCH ||--o{ QUESTION_VERSION : prepares
```

## Bảng và ràng buộc
| Bảng | Cột chính (ngoài id UUID nếu không ghi khác) | Constraint / ghi chú |
|---|---|---|
| hsk_level | level_no smallint, name | unique level_no; 1–3 trong MVP |
| lesson | level_id FK, external_id, lesson_no, title | unique(level_id,lesson_no), external_id unique |
| knowledge_item | external_id, kind, hanzi, pinyin, meaning_vi, grammar_pattern, metadata jsonb, active | kind VOCABULARY/GRAMMAR; external_id unique |
| lesson_item | lesson_id, item_id | composite PK, FK cả hai |
| question | external_id, created_at | external_id unique, định danh ổn định |
| question_version | question_id, version_no, skill, type, prompt jsonb, answer_key jsonb, explanation, stimulus_version_id nullable, import_batch_id nullable, review_status, reviewed_at, reviewed_by nullable, source_metadata jsonb, schema_version | unique(question_id,version_no); nội dung bất biến sau review/publish; sửa tạo version mới |
| question_item | question_version_id, item_id | composite PK |
| question_lesson | question_version_id, lesson_id | composite PK; ít nhất một lesson khi publish |
| stimulus_version | external_id, version_no, kind, text_content, metadata jsonb | unique(external_id,version_no); LISTENING/READING; bất biến |
| app_user | issuer, google_sub, email, display_name, role, status, created_at | unique(issuer,google_sub); USER/ADMIN, ACTIVE/LOCKED |
| guest_session | token_hash, last_active_at, created_at | unique token_hash; token ngẫu nhiên mạnh, không lưu plaintext |
| attempt | user_id nullable, guest_session_id nullable, mode, status, config_snapshot jsonb, started_at, expires_at nullable, finished_at nullable, last_active_at, earned_score, max_score | XOR owner; IN_PROGRESS/SUBMITTED/EXPIRED/CANCELLED; deadline nullable |
| attempt_question | attempt_id, question_version_id, position, max_score, flagged, context_snapshot jsonb | unique(attempt_id,position), unique(attempt_id,question_version_id); snapshot nhãn bài/mục/nhóm, thứ tự options |
| attempt_answer | attempt_question_id PK/FK, answer_data jsonb, revision, saved_at, confirmed_at nullable, earned_score nullable, grading_status nullable | một đáp án hiện tại; khóa sửa khi chấm; score 0..max (service check) |
| attempt_audio | attempt_id, stimulus_version_id, successful_plays, reserved_plays | composite PK; quota atomic, reservation timeout/idempotency cần thiết kế |
| audio_cache | cache_key, storage_ref, byte_size, created_at, expires_at | unique cache_key; không lưu audio lớn trong DB nếu có storage phù hợp |
| import_batch | scope_key, status, file_hash, report jsonb, created_by nullable, created_at | VALIDATED/REJECTED/DRAFT/PUBLISHED/SUPERSEDED; report không chứa PII dư thừa |
| content_release | scope_key, batch_id nullable, previous_release_id nullable, status, published_at | một ACTIVE mỗi scope; previous là mốc trước replace đầu |
| release_question | release_id, question_version_id | composite PK; không có hai version cùng question trong release (service/constraint bổ sung) |
| system_setting | key PK, value jsonb, updated_at, updated_by nullable | validate kiểu/range; không chứa secret |
| audit_event | actor_id nullable, action, target_type, target_id, metadata jsonb, created_at | tối thiểu hóa PII; retention riêng |

## Index và vòng đời
Index lesson(level_id), lesson_item(item_id), question_lesson(lesson_id), question_item(item_id), question_version(skill,type), attempt(user_id,status,finished_at), attempt(guest_session_id,status), attempt(status,last_active_at), attempt(status,expires_at), release_question(question_version_id). Partial unique index guest_session_id WHERE status='IN_PROGRESS' bảo đảm Guest chỉ một bài; User lock hàng user khi tạo/chuyển và đếm active. CHECK XOR owner: `(user_id IS NULL) <> (guest_session_id IS NULL)`. Khi xóa attempt, cascade attempt_question/answer/audio; FK question_version RESTRICT. Khi xóa user, xóa attempts và session, audit actor SET NULL và scrub metadata. Không cascade xóa nội dung chung. Guest hết hạn xóa attempts trước session. Lịch sử EXPIRED được coi là đã hoàn thành nếu đã chấm (đề xuất). Không tạo bảng history riêng.

## Versioning và publish
v0.1 seed một release mẫu, chỉ query câu thuộc active release. Scope vật lý đề xuất là HSK level × skill; import cả HSK là tập 5 scope, publish/rollback atomic theo tập scope. Cần kiểm tra rollback chồng lấn: từ chối nếu một scope đã bị release mới hơn thay đổi, báo rõ; không ghi đè ngầm. Lần publish đầu tạo release với câu đã duyệt, retire release trước; bổ sung thêm membership cùng release (không đổi version câu đã có). Rollback đổi active pointer về release trước; giữ version được attempt tham chiếu. Nội dung lesson/item thay đổi cần snapshot nhãn và quản lý version/release riêng trước khi hỗ trợ replace kiến thức; không xóa item còn tham chiếu. Đây là điểm thiết kế CMS chưa chốt, không cản v0.1. Dọn version chỉ khi không còn active/previous/draft/attempt tham chiếu và chính sách quyền nội dung cho phép.

## Migration theo phiên bản
V1: hsk_level, lesson, knowledge_item, lesson_item, question, question_version, question_item, question_lesson, stimulus_version, guest_session, app_user (owner schema), attempt, attempt_question, attempt_answer, content_release, release_question; seed local riêng (không đưa dữ liệu mẫu vào production mặc định). Các FK import_batch/reviewed_by chưa cần có thể thêm ở migration sau. V2: index/timer/flags nếu chưa có, auth session persistence. V3: audio tables. V4: import_batch, review/publish metadata, release constraints. V5: system_setting, audit_event, cleanup. Tách schema migration và seed; test migration trên PostgreSQL sạch và upgrade từ bản trước.

## Ví dụ JSON
```json
{"prompt":{"text":"Chọn nghĩa của 学生","options":[{"id":"a","text":"Học sinh"},{"id":"b","text":"Giáo viên"}]},"answer_key":{"optionId":"a"},"type":"SINGLE_CHOICE","skill":"VOCABULARY","schema_version":1}
```
Không gửi answer_key trong DTO câu hỏi chưa được phép xem đáp án. Các JSON payload khác theo PROJECT_SPEC; validate ID option/token và kiểu dữ liệu, không tin điểm từ client. Dữ liệu ví dụ tự biên soạn, không gán là bài chính thức giáo trình.
