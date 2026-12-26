# Prompt: T11 — Google OIDC, logout và phân quyền

## CONTEXT

- Đọc T11–T12 trong `docs/BACKLOG.md`, hợp đồng API và quy tắc bảo mật trong `docs/ARCHITECTURE.md`, cùng bảng `app_user` trong `docs/DATABASE.md` và `backend/src/main/resources/db/migration/V1__database_foundation.sql`.
- Bám theo `backend/src/main/java/com/chineselearning/common/SecurityConfig.java`, `GuestSessionController` và `GuestSessionServiceImpl` để giữ hợp đồng guest, ownership và CSRF. Frontend dùng `frontend/src/lib/guestSession.ts` và `frontend/src/lib/api.ts` làm tham chiếu.

## TASK

Tích hợp Google OIDC vào ứng dụng Spring Boot và React. Sau callback thành công, tìm hoặc tạo `app_user`, thiết lập phiên đăng nhập và cung cấp `GET /api/v1/me` để UI hiển thị người dùng và role. Thêm thao tác đăng nhập và đăng xuất trên UI. Chốt route logout, response DTO và hành vi khi chưa đăng nhập trong plan.

## RULES

- Dùng Spring Security OAuth2 Client để xác thực. Lấy `issuer` và `sub` từ danh tính OIDC đã xác thực, lưu theo khóa duy nhất `(issuer, google_sub)`. Email chỉ là dữ liệu hồ sơ. Dựa vào ràng buộc DB để xử lý cả callback đồng thời.
- User mới luôn có role `USER`. Lấy quyền từ DB phía server, giữ role đã cấp và bỏ qua mọi role từ Google hoặc client. Chặn tài khoản `LOCKED` và vô hiệu hóa phiên của tài khoản đó theo quy tắc kiến trúc.
- Đổi session ID sau login. Logout ứng dụng dùng POST có CSRF và vô hiệu hóa phiên trên server. Dùng cookie phiên theo cấu hình bảo mật của dự án. Lấy Google client ID và client secret từ cấu hình môi trường, giữ secret và token ngoài repo, log và frontend.
- Giữ luồng Guest Practice và quyền sở hữu hiện tại. Việc chuyển attempt của guest thuộc T12. Admin UI và quản trị role nằm ngoài T11.

## DEFINITION OF DONE

- [ ] Login lần đầu tạo đúng một `app_user` với role `USER`. Login lại cùng issuer/sub dùng lại user dù email đổi. Cùng email với issuer/sub khác không gộp tài khoản.
- [ ] Login lại giữ role `ADMIN` đã cấp sẵn trong DB. Claim từ Google hoặc dữ liệu gửi từ client không nâng quyền. Tài khoản `LOCKED` không truy cập được tài nguyên yêu cầu đăng nhập.
- [ ] UI hiển thị trạng thái đăng nhập theo `/me`. Logout hợp lệ đưa UI về trạng thái guest và phiên cũ mất quyền. Logout thiếu CSRF bị từ chối.
- [ ] Backend tests, frontend build và smoke Guest Practice chạy đạt. Ghi kết quả smoke Google thật khi môi trường có cấu hình hợp lệ và nêu rõ nếu bước này chưa chạy.

## PLAN — làm trước khi code

1. Liệt kê file tạo mới với đường dẫn và mục đích.
2. Liệt kê file cần sửa, vị trí sửa và hợp đồng API đề xuất. Trình bày cách tích hợp OIDC vào phiên hiện có và cách xử lý khi chưa cấu hình Google.
3. Nêu thứ tự triển khai và các bước kiểm chứng.
4. Nêu rủi ro với phiên guest, CSRF, cập nhật đồng thời, phân quyền và cấu hình redirect qua Vite hoặc reverse proxy.

Chờ tôi xác nhận plan trước khi sửa code.
