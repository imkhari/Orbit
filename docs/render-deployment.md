# Deploy Orbit trên Render

## Backend demo — cập nhật 14/12/2026

- API base: **https://orbit-api-qxaz.onrender.com/api/v1**.
- [Health HTTPS](https://orbit-api-qxaz.onrender.com/api/v1/health) trả `200`, `status=UP`.
- Render service `orbit-api`, Free, Singapore; Docker, root `backend`, branch `dev`.
- Runtime source đã kiểm chứng: `6ecfeb81e0829ef962b751521e02543d8e9a33a0`;
  [deploy Live](https://dashboard.render.com/web/srv-dcfbf66gekts73ahl3b0/deploys/dep-dcfe34ugekts73apl920),
  [CI xanh](https://github.com/imkhari/Orbit/actions/runs/49144294249).
- Neon gốc `orbit_db`: Flyway V3 up-to-date, Hibernate validate thành công.
- Root `/` trả JSON 404 vì đây là backend API, không có website ở đường dẫn gốc.
  `/tasks`, `/auth/me` chưa đăng nhập trả 401; forgot-password trả 503 với code
  `EMAIL_DELIVERY_UNAVAILABLE` theo chế độ demo đã chọn.
- Chỉ chuyển bộ biến DB/JWT và cấu hình demo cần thiết sau khi chủ dự án cho phép;
  không upload toàn bộ config riêng, không commit secret. File env tạm đã xóa.
- Google OAuth/Calendar và Gemini đã cấu hình trên Render bằng đúng biến cần thiết.
  Gemini thật 3/3 lượt cuối; Google sign-in và Calendar hai chiều qua browser/API thật.
  Xem [kết quả và phạm vi chưa nghiệm thu](provider-release-verification-2026-12-14.md).
- EAS preview đã trỏ URL này; APK 1.0.1 đã build và kiểm tra chữ ký/URL. Xem
  [bằng chứng APK](apk-preview-verification-2026-12-14.md). Chưa nghiệm thu điện thoại thật.

Chi tiết và giới hạn tại [báo cáo triển khai](render-deployment-verification-2026-12-13.md).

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

## Database đã chốt: giữ Neon PostgreSQL

Theo yêu cầu mới nhất của chủ dự án, bản deploy dùng **Neon PostgreSQL**, backend
chạy trên **Render**. SQLite vẫn dùng cho local; không tạo database Render mới
và không tự chuyển dữ liệu, tài khoản hoặc cấu trúc database cloud.

Cấu hình Neon gốc đã được khôi phục trong
`backend/src/main/resources/application-secret.yml` từ bản build local.
Chỉ phần `spring.datasource` được khôi phục; Google, Gemini và JWT giữ nguyên.
File này được Git/Docker bỏ qua và **không tự được Render đọc**.

Production lấy `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` từ Environment của Render.
Dùng đúng Neon project/branch/database đã có; không dùng hostname hoặc username
của nhà cung cấp khác. Mẫu không chứa credential:

```dotenv
SPRING_PROFILES_ACTIVE=production
DB_URL='jdbc:postgresql://your-neon-host.neon.tech:5432/your_database?sslmode=verify-full'
DB_USERNAME=
DB_PASSWORD=
DB_POOL_SIZE=5
```

Copy hostname/database/role từ kết nối Neon hiện tại, giữ password ở trường
DB_PASSWORD riêng. Nếu dùng URL từ Neon Console, đổi tiền tố `postgresql://`
thành `jdbc:postgresql://` và tách user/password thành biến riêng; không làm mất
tham số TLS của kết nối. Không đưa connection URL chứa credential vào Git/chat.

Gỡ các override schema đã điền trong form trước đó:
`SPRING_FLYWAY_SCHEMAS`, `SPRING_FLYWAY_DEFAULT_SCHEMA`,
`SPRING_JPA_PROPERTIES_HIBERNATE_DEFAULT_SCHEMA`; bỏ `currentSchema=orbit` khỏi
DB_URL nếu chỉ được thêm trong lần thử chuyển provider. Giữ schema mặc định/cũ
của Neon; không di chuyển bảng đã tồn tại hoặc tạo schema mới tự động để né lỗi.

File `backend/.env.production.local` là bản chuẩn bị riêng cho Render, được Git
bỏ qua; phần database đã đổi về Neon. Giữ JWT/email và các giá trị riêng khác,
không upload hoặc in toàn bộ file. Mẫu public là `backend/.env.production.example`.
Spring không tự load dotenv hoặc secret local trong profile production.

**Cập nhật kiểm tra Neon:** MCP đã đọc được đúng database `orbit_db`; direct
connection cùng endpoint/credential đã trả SELECT 1 qua TLS verify-full, trong
khi pooled từ máy local vẫn timeout. File env production riêng đã dùng direct.
Database đã được tiếp nhận vào Flyway V3 sau khi thử trên nhánh Neon riêng,
backup và phục hồi kiểm chứng. Theo lựa chọn của chủ dự án, nhánh gốc đã bổ sung
5 index/3 FK; dữ liệu cả 11 bảng khớp trước/sau. Xem
[quy trình và bằng chứng](flyway-legacy-adoption.md) và
[preflight ban đầu](neon-deployment-preflight-2026-12-13.md). Không chạy lại V1,
reset dữ liệu hoặc bật baseline-on-migrate trong cấu hình Render.

CI kiểm tra Docker production trên PostgreSQL tạm, schema mặc định, health và
register/login/task. Kết quả CI không chứng minh kết nối Neon thật. Các báo cáo
CI cũ dùng schema riêng là bằng chứng lịch sử, không là cấu hình deploy hiện tại.

**Bản deploy hiện tại là demo không email, theo lựa chọn chủ dự án.** Đặt
`MAIL_MODE=disabled`; không cần MAIL_API_KEY/MAIL_FROM. Backend trả HTTP 503 với
code `EMAIL_DELIVERY_UNAVAILABLE` cho gửi mã/reset mật khẩu và xác nhận/xóa tài
khoản, trước khi tạo mã hoặc sửa dữ liệu. Mobile hiển thị rõ bằng Việt/Anh.
Đăng ký, đăng nhập, đổi mật khẩu khi biết mật khẩu cũ và luồng task vẫn hoạt động.
Không log mã xác nhận, không báo đã gửi email, không bỏ qua xác minh xóa tài khoản.

Bản release đầy đủ đặt `MAIL_MODE=resend`, API key thật và MAIL_FROM thuộc domain
đã xác minh; mặc định production vẫn yêu cầu Resend. Không dùng giá trị giả hoặc
`MAIL_MODE=development` trên public backend. [Domain Resend](https://resend.com/docs/dashboard/domains/introduction).

Render Free chỉ phục vụ thử nghiệm/demo, có giới hạn thời gian hoạt động,
lưu trữ và vòng đời database. Kiểm tra điều khoản/gói hiện tại trước khi tạo;
không tự chọn gói trả phí. [Giới hạn chính thức](https://render.com/docs/free).

## Thiết lập Web Service

| Trường | Giá trị |
| --- | --- |
| Repository | https://github.com/imkhari/Orbit |
| Branch | dev (đến khi chốt merge main) |
| Name | orbit-api; nếu trùng, chọn tên còn trống và dùng URL Render thực tế |
| Region | Singapore cho backend đã chuẩn bị; xác minh vùng Neon khi triển khai, không tự di chuyển database |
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
| DB_URL | JDBC Neon hiện có, đúng host/database và TLS; không dùng URL placeholder khi deploy |
| DB_USERNAME / DB_PASSWORD | Credential riêng của database Orbit |
| JWT_SECRET | Chuỗi ngẫu nhiên ≥32 byte, giữ ổn định qua restart |
| MAIL_MODE | disabled cho bản demo hiện tại; resend khi đủ email cho release đầy đủ |
| MAIL_API_KEY / MAIL_FROM | Chỉ bắt buộc với MAIL_MODE=resend; dùng key và sender thật |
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
2. Thử register/login, task và AI fallback/Gemini thật. Với demo disabled, kiểm
   tra reset/delete trả thông báo chưa khả dụng và giữ tài khoản nguyên vẹn.
   Chỉ nghiệm thu gửi/nhận reset email khi đã bật resend và cấu hình thật.
3. Bật Google, nghiệm thu lại OAuth và Calendar trên URL HTTPS mới.
4. Đặt EXPO_PUBLIC_API_URL=https://<backend>/api/v1 trong EAS preview environment.
5. Build APK, ghi build ID/SHA/checksum, thử điện thoại thật theo release-handoff.

Không dùng URL dự đoán hoặc trang Render loading làm bằng chứng backend đã UP.
Không thay SQLite local; production là database riêng và không tự có dữ liệu local.
