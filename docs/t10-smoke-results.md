# T10 — Nghiệm thu Practice ngày 26/12/2026

Chạy Playwright trên Chromium 148.0.7778.96 headless với Vite, Spring Boot profile local và PostgreSQL thật. Mobile dùng viewport và cảm ứng mô phỏng. Mỗi lượt dùng phiên Guest mới.

| Viewport | Câu 1 xác nhận sai | Câu 1 xác nhận đúng | Câu 2 nháp, câu 3 trống |
| --- | --- | --- | --- |
| Desktop 1440 × 900 | Pinyin · 0/3 | Hanzi · 1/3 | 0 điểm mỗi câu |
| Mobile 390 × 844 | Trắc nghiệm · 0/3 | Hanzi · 1/3 | 0 điểm mỗi câu |

## Cách chạy lại và kết quả

1. Khởi động local theo README. Mở phiên mới tại http://127.0.0.1:5173, chọn Xem bài học ở HSK 1, chọn Gọi tên người → Cấu hình luyện tập → Tùy chỉnh → 3. Chờ preview rồi bắt đầu.
2. Nhập câu 1, chờ Đã lưu, bỏ qua sang câu 2 rồi quay lại câu 1. Reload giữ nguyên nội dung hoặc lựa chọn. Xác nhận đáp án hiển thị feedback và khóa ô trả lời.
3. Sang câu 2. Ở lượt trả lời đúng, reload lần nữa tại đây. Lưu câu 2 nhưng không xác nhận, bỏ qua sang câu 3 và nộp ngay. Xác nhận nộp trong hộp thoại.
4. Mở cả ba câu trong report. UI và response result đều ghi nhận 2 câu chưa trả lời/xác nhận. Câu 2 còn đáp án đã lưu, câu 3 không có đáp án người dùng. Cả ba có đáp án chuẩn và dữ liệu giải thích. Tổng điểm khớp câu 1, lần lượt 0% và 33,33%. Lặp lại với câu 1 đúng và sai trên mỗi viewport. Loại câu thay đổi theo đề.

## Kiểm tra đáp án trước khi nộp

- Theo dõi các response dưới `/api/v1/attempts` gồm active, preview, tạo đề, đọc lại attempt, answers và progress. Không thấy khóa đáp án, cờ lựa chọn đúng, gradingStatus, feedback hoặc explanation ở câu chưa xác nhận. Trường answer khi lưu chứa dữ liệu Guest nhập.
- Response confirm có correctAnswer, explanation, gradingStatus và điểm. Sau reload ở câu 2, chỉ câu 1 có trạng thái CONFIRMED và feedback. Lần kiểm tra đầu sau reload báo nhầm gradingStatus do đọc sai trường trạng thái. Đã đối chiếu practiceApi.ts và chạy lại cả hai viewport.
- Kiểm tra DOM, localStorage và sessionStorage tại câu 1 trước confirm và câu 2, 3 trước submit. Không thấy dấu hiệu lộ đáp án chuẩn cho câu chưa xác nhận trong các bước đã thử.
