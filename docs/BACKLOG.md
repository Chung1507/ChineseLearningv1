# ChineseLearning — Development Backlog v1.0

Tất cả task chưa thực hiện. Thứ tự đề xuất cho một developer; không ước lượng ngày khi chưa biết thời gian rảnh. Hoàn thành lát cắt dọc trước khi mở rộng. Mỗi task có điều kiện nghiệm thu tối thiểu.

## v0.1 — Core Practice (bắt đầu ngay, local)
| ID | Task | Điều kiện hoàn thành |
|---|---|---|
| T01 | Git, backend Initializr, frontend Vite, PostgreSQL compose | backend health UP; frontend mở được; không commit secrets |
| T02 | Flyway V1, seed tự biên soạn 2 bài, khoảng 20–30 câu | migrate DB sạch; seed chỉ local; FK/unique hoạt động |
| T03 | Guest session + ownership + CSRF | guest A không đọc/sửa attempt B; cookie an toàn |
| T04 | API HSK/lesson/item và trang danh sách | chọn bài, hiển thị Hanzi/Pinyin/nghĩa |
| T05 | Question contract + grader SINGLE_CHOICE, HANZI_INPUT, PINYIN_INPUT | unit test đúng/sai, dấu/số thanh, input sai kiểu |
| T06 | Preview và sinh đề Practice | đủ số câu, không trùng, thiếu trả 422, freeze version |
| T07 | Attempt API, save/confirm/submit | reload giữ dữ liệu đã lưu; confirm lặp không đổi điểm; không sửa câu đã chấm |
| T08 | UI cấu hình và làm bài | chọn lesson, số câu; một câu/lần, skip/revisit, feedback; responsive cơ bản |
| T09 | Report cơ bản | điểm tổng, từng câu, đáp án/giải thích; bỏ trống 0 |
| T10 | Integration smoke test | luồng từ chọn bài đến report chạy local; không lộ key trước confirm |

**Definition of done v0.1:** một Guest làm bài từ vựng hoàn chỉnh trên desktop/mobile, tải lại trang không mất câu đã lưu, điểm đúng. Chưa cần Admin UI, OAuth, TTS, dữ liệu giáo trình thật. Nếu chia sẻ ngoài local, thực hiện release gate ở cuối trước.

## v0.2 — Test & Account
| ID | Task | Điều kiện hoàn thành |
|---|---|---|
| T11 | Google OIDC, logout, role | login tạo user theo issuer/sub, không tự cấp Admin |
| T12 | Claim guest attempt, giới hạn active | chỉ chuyển bài đang làm, giữ deadline/đáp án, không vượt cap, xử lý xung đột |
| T13 | Test Mode, timer, flag, navigation grid | không lộ đáp án; deadline server; nộp/expire idempotent |
| T14 | Autosave revision, save/exit, resume, lịch sử | stale update không ghi đè; lịch sử chỉ chính chủ; đồng bộ User |
| T15 | Scope và phân bổ đầy đủ, 3 lối vào trang chủ | level/lesson/item, nhiều nhóm, preset/custom, auto/manual, báo thiếu |

## v0.3 — Advanced Practice
| ID | Task | Điều kiện hoàn thành |
|---|---|---|
| T16 | Spike TTS và handwriting (có thể làm song song T01) | xác minh quota/license, browser Mandarin, stroke data và chấm server; ghi quyết định |
| T17 | MULTIPLE_CHOICE, TRUE_FALSE, FILL_IN_BLANK, MATCHING, WORD_ORDER, TRANSLATION | đủ renderer/grader; điểm thành phần và normalization có test |
| T18 | Listening stimulus, TTS/cache/fallback | quota atomic; không lộ transcript Test; lỗi giữ mẫu số; không tự tính phí |
| T19 | Handwriting | touch/mouse, lưu strokes, chấm theo target; không giả định nhận diện tự do |
| T20 | Grammar/reading và report theo nhóm | đủ 5 nhóm, 10 loại; passage chung; điểm theo nhóm |

## v0.4 — Content Management
| ID | Task | Điều kiện hoàn thành |
|---|---|---|
| T21 | Admin guard, CRUD kiến thức/câu hỏi | chỉ Admin; sửa version mới; giữ nguồn nội dung |
| T22 | Excel schema và import | sheets METADATA, LESSONS, VOCABULARY, GRAMMAR, PASSAGES, LISTENING_SCRIPTS, QUESTIONS, QUESTION_OPTIONS, QUESTION_ANSWERS, QUESTION_KNOWLEDGE; external IDs; không thực thi formula/macro |
| T23 | Strict validation và report | lỗi một dòng từ chối toàn file; báo sheet/row/column; bank không đổi |
| T24 | Review và publish | review từng/bulk; publish subset thay toàn scope; thêm phần còn lại không mất câu trước |
| T25 | Rollback và overlap | khôi phục previous scope atomic; xung đột báo lỗi; attempt cũ không đổi |

## v0.5 — System Completion
| ID | Task | Điều kiện hoàn thành |
|---|---|---|
| T26 | Report nâng cao, luyện lại câu sai | theo bài/mục/nhóm; không đánh giá nhóm chưa test; retry tạo attempt mới |
| T27 | Admin user management | tìm/xem cơ bản, khóa/mở, revoke session; không xem bài riêng |
| T28 | Settings và snapshot | validate range, audit; không đổi quy tắc attempt đã tạo |
| T29 | Retention job | xóa đúng hạn theo policy; cascade; chạy lại an toàn; không xóa bank |
| T30 | Xóa bài/lịch sử/tài khoản | ownership, xác nhận, reauth khi xóa account, revoke session, không xóa Google |

## v1.0 — Full MVP
| ID | Task | Điều kiện hoàn thành |
|---|---|---|
| T31 | Xác minh giáo trình và quyền nội dung | tên/edition/nguồn/license; không publish nếu thiếu quyền |
| T32 | Chuẩn bị HSK1–3, AI ngoài hệ thống, review | đủ bài và nhóm theo tiêu chí coverage được chốt; kiểm tra tiếng Trung |
| T33 | Responsive/i18n/security regression | desktop/tablet/mobile; UI tiếng Việt; test ownership, deadline, CSRF, import, audio, delete |
| T34 | Production và backup/restore | HTTPS, env secrets, CI, health, restore thử; quota/cost kiểm chứng |
| T35 | Bạn bè UAT | thử luồng thực tế, ghi lỗi, sửa lỗi chặn phát hành |

## Release gate áp dụng cả bản thử cho bạn bè
Nội dung hợp pháp/tự biên soạn; HTTPS; ownership và CSRF; rate limit; không lộ answer key; chính sách dữ liệu và cơ chế xóa phù hợp; backup/restore; kiểm tra chi phí. Có thể đưa T29/T30/T34 lên sớm nếu public trước v1.0. Không bắt buộc triển khai toàn bộ CMS mới thử local.

## Khởi tạo ngay
1. Spring Initializr: Maven, Java 21, package com.chineselearning, dependencies Web, Validation, JPA, PostgreSQL, Flyway, Security, Actuator; OAuth2 Client có thể thêm v0.2. Chọn Boot ổn định và tương thích, không chọn snapshot.
2. Tạo frontend: `npm create vite@latest frontend -- --template react-ts` rồi `cd frontend && npm install && npm run dev` (Node LTS tương thích Vite).
3. Tạo PostgreSQL local bằng compose, cấu hình datasource qua env; chạy `docker compose up -d db` sau khi tạo compose.yaml. Backend chạy `./mvnw spring-boot:run` trong backend (Windows: mvnw.cmd). Không có source/compose thực tế trong gói tài liệu này.
4. Viết migration V1 và seed local, sau đó API GET /levels và UI gọi API. Đây là commit nghiệp vụ đầu tiên.

## Open decisions (không chặn khởi tạo)
Giáo trình/license (chặn publish nội dung), TTS/free hosting (chặn cam kết production), handwriting algorithm, chuẩn hóa Pinyin/translation, điểm thành phần, defaults, overlap CMS và version kiến thức, retention/backup/legal, coverage HSK1–3, NFR định lượng. Các giá trị và giải pháp trong docs là đề xuất, điều chỉnh bằng commit nhỏ; không cần quy trình Change Request nặng.

## Cập nhật kiến trúc v1.1
T01: Backend dùng package by layer: controller, service, service.impl, repository, entity, dto.request, dto.response; thêm package hỗ trợ khi cần. Các task sau tuân thủ ARCHITECTURE.md v1.1. Không thay đổi phạm vi hoặc thứ tự task.
