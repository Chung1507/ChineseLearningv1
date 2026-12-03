# ChineseLearning — Architecture v1.1

Backend đã chọn Layered Architecture (package by layer), monolith, một repository, một PostgreSQL, một React SPA. Không microservices, Redis, Kafka hoặc Kubernetes ban đầu. Spring Boot và React đã xác nhận; các thư viện khác là lựa chọn kỹ thuật có thể thay đổi.

## Stack
Java 21 LTS, Spring Boot dòng ổn định tương thích Java 21 (chọn tại Spring Initializr), Maven Wrapper, Spring Web, Validation, Data JPA, Security, OAuth2 Client, Flyway, PostgreSQL driver, Actuator; React + TypeScript + Vite, React Router, TanStack Query, Ant Design, fetch hoặc Axios (chọn một: fetch mặc định), Vitest. JUnit, Testcontainers PostgreSQL cho integration test. Apache POI khi làm import; Hanzi Writer khi làm viết; springdoc chọn bản tương thích Boot. Không pin phiên bản chưa kiểm chứng.

```mermaid
flowchart LR
 U[Browser React] -->|HTTPS /api/v1| B[Spring Boot]
 B --> D[(PostgreSQL)]
 B --> G[Google OIDC]
 B --> T[TTS provider]
 B --> C[Audio cache]
 U -. Practice fallback .-> W[Web Speech API]
```

## Repository
```text
backend/
  pom.xml
  src/main/java/com/chineselearning/
    ChineseLearningApplication.java
    controller/     # REST API, admin subpackage khi cần
    service/        # interface nghiệp vụ
      impl/         # @Service, transaction và nghiệp vụ
    repository/     # Spring Data JPA
    entity/         # JPA entities
    dto/
      request/
      response/
    mapper/         # entity <-> DTO
    enums/
    exception/      # custom exceptions, global handler
    config/
    security/       # session, ownership, Google OIDC
    strategy/
      grading/      # grader interface và implementations
    scheduler/      # retention, expiry
    util/           # tiện ích thuần
  src/main/resources/db/migration/
  src/test/
frontend/
  src/app/          # router, providers
  src/features/     # knowledge, practice, test, account, admin
  src/components/   # shared UI
  src/lib/          # api client, types, i18n
  src/locales/vi/
docs/
compose.yaml
.env.example
.gitignore
README.md
```
Backend tổ chức theo layer, không tạo package feature ở cấp gốc. Controller gọi Service interface, ServiceImpl gọi Repository; Repository thao tác Entity. DTO dùng tại biên API, mapper chuyển đổi dữ liệu. Không gọi Repository trực tiếp từ Controller. Tạo interface/impl cho service nghiệp vụ theo quy ước; không tạo abstraction phụ cho mọi helper. Chỉ tạo class/package khi cần. Không serialize JPA entity trực tiếp. Service transaction điều phối nghiệp vụ; grader thuần, không phụ thuộc HTTP/database. QuestionType enum + registry Map<QuestionType, Grader>. Frontend renderer registry theo type. Schema payload versioned; validate khi import và trả lời.

## API tối thiểu (v0.1)
Prefix `/api/v1`; JSON; lỗi theo Problem Details với code ổn định, fieldErrors nếu có. IDs UUID. GET chỉ đọc, mutation CSRF-protected.
| Method / path | Chức năng |
|---|---|
| GET /session | Khởi tạo/đọc phiên guest, CSRF token theo cấu hình |
| GET /levels | Danh sách HSK |
| GET /levels/{id}/lessons | Bài học |
| GET /lessons/{id}/items | Kiến thức |
| POST /attempts/preview | Kiểm tra số câu đủ theo cấu hình |
| POST /attempts | Tạo đề cố định, trả attemptId |
| GET /attempts/{id} | Đề, trạng thái, câu trả lời của chính chủ; không key chưa được phép |
| PUT /attempts/{id}/questions/{qid}/answer | Lưu đáp án; revision chống ghi đè cũ |
| POST /attempts/{id}/questions/{qid}/confirm | Practice chấm một câu; idempotent |
| POST /attempts/{id}/submit | Nộp và chấm; idempotent |
| GET /attempts/{id}/report | Báo cáo khi kết thúc |
| POST /attempts/{id}/cancel | Hủy có xác nhận |

Ví dụ tạo bài: `{ "mode":"PRACTICE", "scope":{"lessonIds":["uuid"]}, "skills":["VOCABULARY"], "questionCount":10, "distribution":null, "durationSeconds":null }`. Scope có đúng một loại levelIds/lessonIds/itemIds; itemIds chỉ từ vựng/ngữ pháp; chọn câu liên kết ít nhất một mục (đề xuất). Preview không giữ chỗ; create kiểm tra lại. Trả 422 nếu thiếu câu, 409 nếu xung đột trạng thái/revision/giới hạn, 404 nếu không sở hữu.

## API bổ sung theo milestone
v0.2: Google OAuth redirect/callback, logout, GET /me, GET /attempts?status=..., POST /attempts/{id}/claim (chuyển ownership qua session đã xác thực), flag question, timer. v0.3: POST /attempts/{id}/audio/{stimulusId}/play (atomic quota, không gửi transcript Test), streaming endpoint có quyền. v0.4: /admin/imports, validate/report, review, publish, rollback; v0.5: /admin/users, /admin/settings, DELETE /me/history/{id}, DELETE /me/history, DELETE /me (reauth), POST /attempts/{id}/retry-wrong. Swagger phát sinh từ code, không cần tài liệu API riêng.

## Security và concurrency
Ưu tiên cùng origin: reverse proxy hoặc phục vụ SPA build cùng backend; local Vite proxy /api. Session cookie HttpOnly, Secure ở production, SameSite Lax, CSRF token cho mutation; không JWT/localStorage nếu không cần. Google OIDC dùng issuer+sub, không dùng email làm khóa. Rotate session sau login; xác minh guest ownership trước chuyển; không tự cấp Admin. Mọi endpoint kiểm tra owner và trạng thái server-side; Admin không xem bài người khác. Rate limit tạo bài, import, audio; giới hạn payload và file; không log token/đáp án cá nhân. Tài khoản khóa phải vô hiệu hóa phiên. Cấp Admin đầu tiên bằng thao tác quản trị ngoài UI, bảo vệ Admin cuối cùng. Transaction + row lock cho submit, confirm, audio quota, giới hạn active attempts và publish. Deadline server UTC; submit lặp trả kết quả cũ. Client debounce autosave, hiển thị pending/saved/error; chỉ xác nhận đã lưu khi server ACK. Không hứa offline đầy đủ.

## TTS, vận hành
AudioProvider interface; cache key hash(text,voice,locale,provider,version), chỉ cache nếu giấy phép cho phép. Không gửi script Test, giới hạn phát server-side nhưng không thể ngăn người dùng ghi lại audio. Kiểm tra khả dụng khi sinh đề, lỗi runtime giữ điểm tối đa. Không tự bật paid fallback. Practice browser fallback khi có giọng Mandarin. Local compose PostgreSQL; profiles local/prod, env secrets, Flyway migrate; CI build + test. Production HTTPS, backup định kỳ và thử restore, health check không lộ chi tiết, giới hạn log; không dùng dữ liệu thật để test. Scheduler cleanup cần lock nếu nhiều instance và catch-up sau downtime. Hosting, quota, SLA chưa kiểm chứng. Spike TTS/handwriting sớm, trước khi cam kết triển khai đầy đủ.
