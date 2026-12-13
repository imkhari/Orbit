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

**Chưa xác nhận deploy:** lần kiểm tra Neon chỉ đọc trước đó bị timeout; không
khẳng định password sai, database rỗng hoặc Flyway đã chạy. Trước khi deploy cần
xác minh kết nối, backup nếu có dữ liệu và đối chiếu Flyway history/schema. Nếu
Neon chứa schema Hibernate cũ, không tự baseline hoặc chạy V1 lên dữ liệu cũ;
xem [kế hoạch migration](beta-readiness.md). Không xóa/reset database để vượt lỗi.

CI kiểm tra Docker production trên PostgreSQL tạm, schema mặc định, health và
register/login/task. Kết quả CI không chứng minh kết nối Neon thật. Các báo cáo
CI cũ dùng schema riêng là bằng chứng lịch sử, không là cấu hình deploy hiện tại.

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
