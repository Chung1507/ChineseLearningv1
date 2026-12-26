# Nghiệm thu v0.2 — Test & Account

| Task | Tiêu chí | Kết quả |
|---|---|---|
| T11 | Google OIDC, định danh issuer/sub, role và logout | PostgreSQL xác nhận đăng ký lại dùng cùng user dù email đổi, issuer khác tạo user khác và claim role từ Google không cấp Admin. Role được đọc từ DB. Kiểm thử xác nhận khóa tài khoản làm mất phiên và logout POST cần CSRF. Chromium đi tới bước redirect Google với callback đúng port Vite. Callback Google thật chờ OAuth client hợp lệ. |
| T12 | Claim bài khách đang làm, giữ deadline và đáp án, chặn vượt giới hạn | Kiểm tra quyền theo cookie guest, chặn chuyển bài đã kết thúc và chặn vượt giới hạn. Sau khi hủy một bài tài khoản, chuyển lại thành công. Kiểm tra giữ deadline, vị trí, đáp án và revision. Guest cũ mất quyền và yêu cầu lặp trả lại cùng bài. Việc chuyển cập nhật cột chủ sở hữu trên attempt hiện có. |
| T13 | Test, timer, cờ, lưới câu, deadline và nộp lặp | Kiểm tra từ chối confirm trong Test và chặn đọc report trước khi kết thúc. Khi quá hạn, server từ chối ghi mới, chấm đáp án đã lưu và các lần nộp lặp trả cùng kết quả. |
| T14 | Autosave revision, lưu/thoát, resume và lịch sử riêng | Kiểm tra stale revision trả 409 và lần ghi cũ không đè đáp án. Hai phiên đăng nhập mô phỏng của cùng tài khoản đọc được cùng bài và vị trí. Tài khoản khác không xem được bài hoặc lịch sử của chủ sở hữu. |
| T15 | HSK/bài/mục, nhiều nhóm, preset/tùy chỉnh, chia đều/thủ công, báo thiếu | Ba lối vào dùng chung màn hình cấu hình. Kiểm thử xác nhận phạm vi, chia đều có thứ tự ổn định, phân bổ thủ công đúng tổng và thiếu câu được báo theo nhóm. |

## Quyết định nghiệp vụ

- Guest giữ tối đa 1 bài đang làm. Tài khoản mặc định tối đa 10 bài đang làm. Giảm giới hạn bằng `APP_ATTEMPT_ACTIVE_LIMIT` trong khoảng 1–10. Người dùng xác nhận chuyển bài khách từ trang chủ. Nếu đầy, bài vẫn thuộc guest và có thể chuyển lại sau khi giải phóng chỗ.
- Practice không đặt thời gian. Test có thể bỏ giới hạn hoặc đặt 1–180 phút. Deadline UTC tính từ khi server tạo đề và tiếp tục khi thoát. Bài quá hạn được chốt khi có yêu cầu server tiếp theo liên quan đến bài hoặc danh sách của chủ sở hữu.
- Luồng theo nhóm hoặc chế độ dùng tất cả cấp HSK khi chưa có lựa chọn. Số câu mặc định 20, preset 10/20/30/50/100, tùy chỉnh 1–200. Chia đều dành phần dư theo thứ tự mã nhóm. Thiếu dữ liệu giữ nguyên cấu hình để người dùng điều chỉnh.
- Ngân hàng local có dữ liệu mẫu từ vựng. Smoke đa nhóm thêm một mục ngữ pháp vào PostgreSQL riêng. Đề dùng các loại câu có hỗ trợ hiển thị và chấm điểm ở phiên bản hiện tại. Câu có stimulus phụ thuộc phần phát nội dung ở giai đoạn sau.

## Kiểm tra đã chạy

- Backend `mvnw.cmd -q verify` với Spring profile `local` và PostgreSQL 18.1 riêng. 60 kiểm thử đạt.
- Frontend `npm.cmd run build` và `npm.cmd run lint` đạt. Vite báo chunk JS chính vượt ngưỡng cảnh báo 500 kB.
- Chromium headless desktop 1440 × 900. Chạy từ cấu hình Test qua báo thiếu, phân bổ hai nhóm, timer, lưới câu, đánh dấu, lưu/thoát, tiếp tục và nộp. Đáp án đúng đã lưu được chấm 1/2 điểm.
- Chromium xác nhận lối vào theo nhóm mở đúng nhóm mặc định. Với deadline rút ngắn trong DB kiểm thử, giao diện tự chuyển từ đồng hồ về kết quả Hết giờ khi server chốt bài.
- Chromium headless mobile mô phỏng 390 × 844. Chọn mục ngữ pháp qua HSK và bài học. Chạy Guest Practice qua xác nhận, nộp và xem kết quả. Không tràn ngang trang kết quả.
- Xem [README](../README.md#google-oidc-và-v02) để cấu hình callback Google thật.
