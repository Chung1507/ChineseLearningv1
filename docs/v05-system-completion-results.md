# v0.5 — System Completion

## Quyết định nghiệp vụ

- Báo cáo chỉ lập thống kê cho nhóm, bài và mục xuất hiện trong đề đã ghim. Mục có câu nhưng chưa có đáp án được chấm hiển thị trạng thái tương ứng. Luyện lại câu sai gồm câu sai và câu chỉ đúng một phần đã chấm. Đề luyện lại là attempt Practice mới lấy câu còn khả dụng từ ngân hàng hiện hành. Khi có câu hết khả dụng người học xác nhận trước khi dùng phần còn lại.
- Admin tìm theo tên hoặc email và chỉ xem hồ sơ cơ bản. Khóa, mở khóa và thu hồi phiên dùng thế hệ phiên lưu trong PostgreSQL. Phiên cũ bị từ chối ở lần request kế tiếp kể cả khi tài khoản đã mở lại. ID tài khoản trong phiên cũng ngăn phiên cũ hồi sinh nếu cùng danh tính Google đăng ký lại. Admin cuối cùng đang hoạt động được bảo vệ. Phiên đăng nhập từ v0.4 cần đăng nhập lại khi áp dụng v0.5.
- Cấu hình bài mặc định là 10 bài đang làm mỗi tài khoản, tối đa 200 câu, 180 phút và 2 lượt nghe mỗi đoạn Test. Khoảng cho phép lần lượt là 1–10, 1–200, 1–180 và 1–5. Guest vẫn tối đa một bài. Mỗi bài lưu revision và bản quy tắc khi tạo. Deadline và số lượt nghe bài đã tạo giữ nguyên. Bài trước migration dùng mức 2 lượt nghe. Hạn mức tạo bài mới và chính sách dọn dữ liệu đọc giá trị hiện hành. Mỗi lần đổi cấu hình lưu giá trị trước và sau, cập nhật có kiểm tra revision.
- Mặc định dọn phiên khách sau 7 ngày không hoạt động, bài tài khoản bỏ dở sau 30 ngày, bài hoàn thành sau 365 ngày và bài hủy sau 7 ngày. Khoảng cấu hình lần lượt là 1–30, 1–365, 1–730 và 1–90 ngày. Test có thời hạn được chốt vào hạn đã lưu. Lịch sử hoàn thành tính từ lúc kết thúc, gồm bài hết giờ đã chấm. Nhật ký kiểm toán giữ 365 ngày và có thể mất liên kết danh tính khi tài khoản bị xóa. Job chạy mỗi phút mặc định, dùng khóa giao dịch PostgreSQL, bỏ qua hàng đang được xử lý và dọn theo lô qua các lần chạy. Ngân hàng câu hỏi và phiên bản nội dung được giữ.
- Xóa một bài áp dụng cả bài đang làm khi chính chủ xác nhận. Xóa toàn bộ lịch sử chỉ xóa bài đã kết thúc. Xóa tài khoản xóa mọi bài làm của tài khoản, qua cascade xóa câu trong đề, đáp án và lượt nghe. Phiên khách độc lập giữ chính sách của guest.
- Xóa tài khoản cần xác thực lại Google đúng `issuer/sub`, đúng tài khoản ứng dụng và đúng thế hệ phiên với `auth_time` mới. Yêu cầu và quyền xác nhận có thời hạn 5 phút. Sau callback, người dùng bấm xác nhận xóa lần cuối. Luồng từ chối nếu Google thiếu claim hoặc trả thời điểm cũ. Google yêu cầu bật trả claim trong cài đặt dự án. Việc xóa chỉ xử lý tài khoản ChineseLearning. [Google OIDC API Reference](https://developers.google.com/identity/openid-connect/reference), [Google Security Bundle](https://developers.google.com/identity/siwg/security-bundle).

## Nghiệm thu theo task

| Task | Kết quả |
|---|---|
| T26 | Báo cáo chỉ có nhóm trong đề. Đáp án đúng một phần tạo được bài luyện lại mới và báo cáo gốc giữ nguyên. |
| T27 | Tìm hồ sơ, khóa, mở khóa và thu hồi phiên. Phiên từ trước khi khóa vẫn bị từ chối sau mở khóa. Admin không xem được bài của người khác. Bảo vệ quản trị viên cuối cùng. |
| T28 | Từ chối giá trị ngoài khoảng hoặc revision cũ. Ghi audit. Sau khi đổi quota từ 3 xuống 1, bài cũ vẫn phát 3 lần, bài mới chỉ phát 1 lần. Deadline của bài cũ giữ nguyên. |
| T29 | Xóa đúng các bài hết hạn của guest và tài khoản. Câu trong đề, đáp án và lượt nghe bị xóa theo. Ngân hàng và bài còn hạn giữ nguyên qua lần chạy lặp. |
| T30 | Chặn xóa bài người khác và xác nhận sai. Xóa toàn bộ lịch sử giữ bài đang làm. Xóa tài khoản yêu cầu xác thực mới của đúng danh tính. Sau khi xóa, phiên cũ mất quyền kể cả khi người dùng đăng ký lại cùng Google. Callback Google thật chưa được nghiệm thu. |

## Kiểm tra đã chạy

- Backend `mvnw.cmd -q verify` đạt 82 kiểm thử với PostgreSQL 18.1, gồm kiểm thử hồi quy v0.2–v0.4. Migration V4 chạy trên database sạch và trên bản sao v0.4.
- Chromium desktop với HTTP thật và tài khoản kiểm thử xác nhận màn quản trị, khóa/mở khóa, phiên cũ mất quyền, lưu cấu hình, hiển thị audit, xóa từng bài, xóa lịch sử và xóa tài khoản với bằng chứng xác thực mới được mô phỏng. Không gửi yêu cầu đăng nhập đến Google thật.
- Frontend build và lint đạt. Vite vẫn cảnh báo bundle chính vượt ngưỡng 500 kB.
