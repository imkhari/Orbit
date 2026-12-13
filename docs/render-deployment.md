# Deploy Orbit trên Render

## Phần đã chuẩn bị

- Expo: @imkharis-team/orbit-adhd; app.json có owner/projectId, CLI đăng nhập imkhari.
- Backend: Dockerfile Java 17, profile production, user không phải root,
  lắng nghe 0.0.0.0 và PORT do Render cấp (mặc định 8080).
- Build context backend/.dockerignore chỉ cho Maven/source cần thiết; loại file
  application-secret.*, application-local.*, .env và SQLite kể cả trong resources.
- CI có job build image, chạy production với PostgreSQL dùng một lần và kiểm tra health.
  Giá trị mail trong CI chỉ là fixture, không chứng minh gửi email thật.

Docker daemon trên máy phát triển chưa chạy, nên kiểm chứng image phải dựa vào
kết quả job CI thực tế; không ghi đã build container local.

## Database và email — cần hoàn thành trước deploy

**Đã chốt lại provider:** chủ dự án xác nhận dùng Supabase, không tạo database
Render hoặc dùng Neon cũ. Project `orbit`, tổ chức `Uni`, project ref
`auabgjhquvzbmpjcnsvo`, region Mumbai (`ap-south-1`), trạng thái Healthy; giao diện
Schema Visualizer xác nhận `public` chưa có bảng trong lượt kiểm tra 13/12.
Chưa có mật khẩu database hoặc kiểm chứng kết nối JDBC/khởi động ứng dụng thật.

Supabase Connect → Direct → **Session pooler**, Type **JDBC** cho endpoint IPv4.
Thông số quan sát từ đúng project:

```text
DB_URL=jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:5432/postgres?sslmode=require&currentSchema=orbit
DB_USERNAME=postgres.auabgjhquvzbmpjcnsvo
SPRING_FLYWAY_SCHEMAS=orbit
SPRING_FLYWAY_DEFAULT_SCHEMA=orbit
SPRING_JPA_PROPERTIES_HIBERNATE_DEFAULT_SCHEMA=orbit
```

DB_PASSWORD là mật khẩu database Supabase, không phải anon/service-role key.
Nhập trực tiếp trong Render. Không nhúng password vào DB_URL hoặc Git. URI dùng
TLS; xác minh chứng chỉ/CA theo cấu hình Supabase nếu yêu cầu verify-full.

Dùng schema riêng `orbit` để tách users/password hash/token khỏi schema public.
**Không thêm orbit vào Exposed schemas và không cấp quyền anon/authenticated**.
CI kiểm tra production container tạo bảng trong orbit và auth/task hoạt động;
không thay thế kiểm tra Supabase thật. Flyway chỉ tạo schema/bảng khi chủ dự án
deploy sau khi hoàn tất env; chưa chạy migration lên Supabase trong lượt kiểm tra.
[Hướng dẫn kết nối](https://supabase.com/docs/guides/database/connecting-to-postgres)
và [custom schemas](https://supabase.com/docs/guides/api/using-custom-schemas).

## Quyết định môi trường và trạng thái triển khai

Chủ dự án chốt dùng Supabase cho bản deploy ngày 13/12/2026. Không tạo database
Render và không dùng Neon. SQLite cá nhân vẫn giữ nguyên, không tự migrate dữ liệu
sang Supabase. URL/username/password Neon cũ đã được gỡ khỏi file secret local để
không vô tình override cấu hình sau này; JWT/Gemini/Google riêng được giữ nguyên.

Mẫu cấu hình chính: `backend/.env.production.example`. File riêng
`backend/.env.production.local` được Git bỏ qua, chỉ dùng để chuẩn bị giá trị
nhập Render; Spring không tự đọc file đó. File có thể chứa JWT/Gemini/key nên
không in, upload, chụp hoặc đưa vào Git. Phải nhập đầy đủ database password và
email thật trước khi deploy; giá trị để trống không được coi là đã cấu hình.

**Chưa deploy:** Docker image và schema riêng đã được CI xác minh với PostgreSQL
tạm ([run 49119890246](https://github.com/imkhari/Orbit/actions/runs/49119890246));
chưa chứng minh kết nối Supabase thật hoặc health URL Render. Không chạy V1 thủ
công, không bật baseline-on-migrate; Flyway sẽ tạo schema riêng và V1–V3 khi
backend khởi động với đầy đủ env. Không thêm orbit vào Data API Exposed schemas.

Nếu database đã có bảng Orbit hoặc Flyway history ngoài dự kiến, dừng để khảo sát
và backup; không xóa bảng để làm deploy chạy qua. Xem [migration](beta-readiness.md).

Email production dùng Resend: cần API key hợp lệ và MAIL_FROM thuộc domain đã
được xác minh; không dùng giá trị giả để vượt ProductionConfiguration. Không
chuyển production sang in mã reset trong log để bỏ qua yêu cầu email.

Render Free chỉ phục vụ thử nghiệm/demo, có giới hạn thời gian hoạt động,
lưu trữ và vòng đời database. Kiểm tra điều khoản/gói hiện tại trước khi tạo;
không tự chọn gói trả phí. [Giới hạn chính thức](https://render.com/docs/free).

## Thiết lập Web Service

| Trường | Giá trị |
| --- | --- |
| Repository | https://github.com/imkhari/Orbit |
| Branch | dev (đến khi chốt merge main) |
| Name | orbit-api; nếu trùng, chọn tên còn trống và dùng URL Render thực tế |
| Region | Singapore cho backend hiện tại; Supabase đã có ở Mumbai, kết nối qua TLS. Không tự di chuyển database |
| Language | Docker |
| Root Directory | backend |
| Dockerfile Path | ./Dockerfile |
| Docker Build Context | . (thư mục backend) |
| Docker Command | Để trống, dùng CMD trong Dockerfile |
| Health Check Path | /api/v1/health |
| Instance Type | Free cho thử nghiệm; không tự nâng gói |

Dùng tab Public Git Repository nếu GitHub integration hiện không cho thấy Orbit;
không mở thêm quyền repo khác chỉ để kết nối. [Docker trên Render](https://render.com/docs/docker).

## Environment trên Render

Nhập trực tiếp giá trị thật trong giao diện Render; không commit file secret hoặc
gửi vào chat. Tên biến và mẫu nằm ở backend/.env.production.example.

| Biến | Nội dung |
| --- | --- |
| SPRING_PROFILES_ACTIVE | production; Docker image đã mặc định giá trị này |
| DB_URL | Session pooler Supabase/JDBC ở trên, TLS và currentSchema=orbit |
| DB_USERNAME / DB_PASSWORD | Credential riêng của database Orbit |
| JWT_SECRET | Chuỗi ngẫu nhiên ≥32 byte, giữ ổn định qua restart |
| MAIL_API_KEY / MAIL_FROM | Resend key và sender đã xác minh |
| GEMINI_API_KEY | Tùy chọn, thiếu key dùng fallback |
| GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET | OAuth client của Orbit khi bật Google |
| GOOGLE_REDIRECT_URI | https://<URL-Render-thực-tế>/api/v1/google/callback |
| GOOGLE_CALENDAR_ENABLED | true khi đủ cấu hình Google/Calendar |
| GOOGLE_CALENDAR_ENCRYPTION_KEY | Khóa Base64 32 byte ổn định cho connection production |

Có thể tạo JWT/key mã hóa trên máy riêng bằng `openssl rand -base64 32`.
Không thay key của dữ liệu đã mã hóa. Thêm callback HTTPS vào đúng OAuth client
Google trước khi thử đăng nhập; giữ callback localhost để tiếp tục local.
Google là tùy chọn, có thể bật sau khi health/auth cơ bản đã qua.

## Sau deploy

1. Kiểm tra build, Flyway và Hibernate validate thành công, health HTTP 200.
2. Thử email auth, gửi/nhận reset email thật, task và AI fallback/Gemini thật.
3. Bật Google, nghiệm thu lại OAuth và Calendar trên URL HTTPS mới.
4. Đặt EXPO_PUBLIC_API_URL=https://<backend>/api/v1 trong EAS preview environment.
5. Build APK, ghi build ID/SHA/checksum, thử điện thoại thật theo release-handoff.

Không dùng URL dự đoán hoặc trang Render loading làm bằng chứng backend đã UP.
Không thay SQLite local; production là database riêng và không tự có dữ liệu local.
