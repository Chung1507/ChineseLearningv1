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
$env:SPRING_PROFILES_ACTIVE = 'local'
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

## Kiểm thử và nghiệm thu T01

- Backend trả HTTP 200 với trường `status` là `UP` ở `GET /actuator/health` khi PostgreSQL hoạt động. Có thể kiểm tra bằng `curl.exe --fail http://127.0.0.1:8080/actuator/health`.
- Chạy `.\mvnw.cmd verify` trong `backend` với profile `local` và PostgreSQL local đang chạy. Smoke test kiểm tra health công khai, không lộ chi tiết hệ thống và chặn các đường dẫn khác theo mặc định.
- Frontend hiển thị tiêu đề ChineseLearning. Chạy `npm.cmd run lint` và `npm.cmd run build` trong `frontend`.
- Chạy `git check-ignore .env` để xác nhận Git bỏ qua cấu hình chứa mật khẩu. `.env.example` để trống mật khẩu.
- Flyway chạy khi backend khởi động và tìm migration trong `backend/src/main/resources/db/migration`. Migration V1 và seed local thuộc T02.

Sau khi dừng hai tiến trình ứng dụng, chạy `docker compose down` từ thư mục gốc để dừng PostgreSQL và giữ volume dữ liệu.
