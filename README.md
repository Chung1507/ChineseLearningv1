# ChineseLearning

Ứng dụng luyện tập và kiểm tra kiến thức tiếng Trung. T01 khởi tạo Spring Boot, React và PostgreSQL cho môi trường local.

## Chạy local trên Windows

Cần JDK 21, Node.js 24 LTS và Docker có Compose v2. Chạy các lệnh sau từ thư mục gốc bằng PowerShell.

```powershell
Copy-Item .env.example .env
notepad .env
```

Điền một mật khẩu local riêng vào `POSTGRES_PASSWORD`. Dùng chữ và số để giá trị được đọc nhất quán bởi cả Compose và Spring Boot. Nếu cổng 5432 đang được dùng, đổi `POSTGRES_PORT` trong cùng tệp trước khi chạy Compose.

```powershell
docker compose up -d --wait db
```

Mở một terminal cho backend.

```powershell
Set-Location backend
.\mvnw.cmd spring-boot:run
```

Mở terminal khác tại thư mục gốc cho frontend.

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

Mở [ChineseLearning](http://127.0.0.1:5173). Backend tại `127.0.0.1:8080` và Vite proxy các request `/api` tới địa chỉ này.

Nếu đã có PostgreSQL local, có thể dùng database rỗng dành riêng cho dự án. Đặt `DB_URL`, `DB_USERNAME` và `DB_PASSWORD` trong môi trường terminal backend để ghi đè cấu hình từ `.env`. Profile `prod` đọc các biến này từ môi trường và bật cờ Secure cho session cookie.

## Google OIDC và v0.2

Để thử đăng nhập local, dùng Google OAuth client loại **Web application** với redirect URI
`http://127.0.0.1:5173/login/oauth2/code/google`. Lưu cấu hình một lần trong `.env.oauth`
ở thư mục gốc dự án. Tệp này được Git bỏ qua. Điền hai giá trị tương ứng sau dấu `=`.

```properties
app.google.client-id=
app.google.client-secret=
```

Từ thư mục `backend`, chạy `mvn spring-boot:run` hoặc `.\mvnw.cmd spring-boot:run`.
Lệnh Maven mặc định dùng profile `local`, tự đọc `.env.oauth` mỗi lần khởi động. Nếu
chưa cấu hình Google, giữ tệp này trống hoặc bỏ qua tệp để dùng Luồng Guest.

Mở ứng dụng qua đúng hostname và cổng đã đăng ký. Trong production cùng origin, reverse proxy
chuyển `/api`, `/oauth2` và `/login/oauth2` đến Spring Boot và chuyển tiếp hostname, giao thức
công khai qua cấu hình proxy tin cậy. Khi proxy đã ghi đè các header chuyển tiếp từ bên ngoài,
đặt `SERVER_FORWARD_HEADERS_STRATEGY=framework` cho backend. Đăng ký callback HTTPS tương ứng
với origin công khai.

Xem [kết quả nghiệm thu T11–T15](docs/v02-test-account-results.md).

## Advanced Practice và audio TTS

Profile `local` có bài **Luyện tập mở rộng** ở HSK 1 với các ví dụ tự biên soạn.
Để bật nghe từ backend, cấu hình `APP_TTS_ESPEAK_EXECUTABLE` bằng đường dẫn tuyệt đối đến
eSpeak NG CLI có giọng `cmn`. Kiểm tra giọng bằng `espeak-ng --voices=cmn` trước khi chạy
backend. Đổi `APP_TTS_CACHE_VERSION` khi đổi phiên bản bộ tổng hợp để phân biệt cache.

Khi chưa có audio backend, Practice có thể dùng giọng Mandarin cục bộ của trình duyệt.
Test cần audio từ cache hoặc backend. Xem [báo cáo v0.3](docs/v03-advanced-practice-results.md)
để biết tiêu chí và cách kiểm thử.

## Quản trị nội dung

Đăng nhập bằng tài khoản có role `ADMIN` trong cơ sở dữ liệu và mở **Quản trị nội dung**.
Màn hình này có mẫu Excel, chỉnh bản nháp, kiểm tra lỗi theo ô, duyệt câu, xuất bản và hoàn tác.
[Xem schema Excel và báo cáo nghiệm thu v0.4](docs/v04-content-management-results.md).

## Quản trị hệ thống và quyền xóa dữ liệu

Tài khoản Admin có thể mở **Quản trị hệ thống** để tìm tài khoản, khóa/mở khóa, thu hồi phiên
và cập nhật giới hạn bài mới hoặc thời hạn lưu dữ liệu. Người dùng quản lý dữ liệu của mình
ở **Lịch sử bài làm**.

Luồng xóa tài khoản dùng callback Google đã đăng ký `/login/oauth2/code/google`. Để xác thực
lại, Google OAuth client cần bật trả claim `auth_time` trong cài đặt bảo mật của dự án.
Ứng dụng chỉ chấp nhận claim xác thực mới của đúng tài khoản.
[Xem quy tắc, mặc định và nghiệm thu v0.5](docs/v05-system-completion-results.md).

## Kiểm thử và nghiệm thu T01

- Backend trả HTTP 200 với trường `status` là `UP` ở `GET /actuator/health` khi PostgreSQL hoạt động. Có thể kiểm tra bằng `curl.exe --fail http://127.0.0.1:8080/actuator/health`.
- Chạy `.\mvnw.cmd verify` trong `backend` với profile `local` và PostgreSQL local đang chạy. Smoke test kiểm tra health công khai, không lộ chi tiết hệ thống và chặn các đường dẫn khác theo mặc định.
- Frontend hiển thị tiêu đề ChineseLearning. Chạy `npm.cmd run lint` và `npm.cmd run build` trong `frontend`.
- Chạy `git check-ignore .env` để xác nhận Git bỏ qua cấu hình chứa mật khẩu. `.env.example` để trống mật khẩu.
- Flyway chạy khi backend khởi động và tìm migration trong `backend/src/main/resources/db/migration`. Migration V1 và seed local thuộc T02.

Sau khi dừng hai tiến trình ứng dụng, chạy `docker compose down` từ thư mục gốc để dừng PostgreSQL và giữ volume dữ liệu.
