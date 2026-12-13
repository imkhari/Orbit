# Orbit — chuẩn bị beta

Báo cáo beta ban đầu mô tả tài khoản, cấu hình môi trường, migration PostgreSQL và hàng đợi phiên tập trung. Quyết định hiện tại: **giữ Neon PostgreSQL cho bản deploy trên Render**, SQLite local giữ nguyên. Cấu hình Neon riêng đã được khôi phục; không tự chuyển dữ liệu hoặc chạy migration trên database cloud. Xem [hướng dẫn Render/Neon](render-deployment.md).

## Chạy local

Từ thư mục `backend`:

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=sqlite,development
```

SQLite lưu tại `backend/orbit-local.sqlite` nếu chạy từ thư mục backend. Có thể đặt `ORBIT_SQLITE_PATH` thành đường dẫn tuyệt đối. Không dùng file này cho các bài kiểm thử có tính phá hủy. Hibernate `update` chỉ dành cho local, không phải công cụ quản lý migration production. Khi đổi nhánh có schema khác nhau, tạo snapshot trước.

PostgreSQL development dùng `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`:

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=development
```

Không bật `sqlite` khi muốn dùng PostgreSQL. Đổi profile chỉ đổi nơi kết nối, không tự sao chép dữ liệu. Development và SQLite được phép đọc `application-secret.yml` đã gitignore. Production không import file secret local này.

## Production

Xem `backend/.env.production.example`. Đây là mẫu khai báo, Spring không tự đọc dotenv. Đặt biến bằng process manager hoặc hệ thống quản lý secret của môi trường triển khai. Không đưa file chứa giá trị thật vào Git hoặc mobile.

| Biến | Mục đích |
| --- | --- |
| `SPRING_PROFILES_ACTIVE=production` | Bật cấu hình production |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL đã có, không phải SQLite |
| `DB_POOL_SIZE` | Mặc định 5 connection, điều chỉnh theo database |
| `JWT_SECRET` | Ít nhất 32 byte ngẫu nhiên, giữ ổn định giữa các lần restart |
| `MAIL_API_KEY`, `MAIL_FROM` | Khóa Resend và địa chỉ gửi trên domain đã xác minh |
| `CORS_ALLOWED_ORIGINS` | Danh sách origin web, phân cách dấu phẩy, mặc định không cho origin web |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_REDIRECT_URI` | Tùy chọn đăng nhập Google, production yêu cầu callback HTTPS |
| `GOOGLE_CALENDAR_ENABLED` | Bật Calendar rõ ràng trong production |
| `GOOGLE_CALENDAR_ENCRYPTION_KEY` | Base64 của 32 byte ngẫu nhiên, giữ ổn định, chỉ bắt buộc khi bật Calendar |
| `GEMINI_API_KEY`, `GEMINI_MODEL` | AI, không cấu hình thì dùng fallback |
| `EXPO_PUBLIC_API_URL` | Chỉ dành cho mobile, HTTPS, kết thúc bằng `/api/v1` |

Production kiểm tra secret trước khi khởi tạo datasource. Không tự sinh JWT key, không seed demo, không bật truy cập ẩn danh hoặc SQL logging. Không ghi reset code vào log. Không đưa `MAIL_MODE=development` vào production.

Backend vẫn cần một nơi chạy riêng cùng HTTPS reverse proxy. Database cloud không thay thế backend. Limiter hiện dùng bộ nhớ của một instance, theo địa chỉ socket peer và endpoint, cửa sổ 15 phút. Không tin `X-Forwarded-For` từ client. Sau reverse proxy các request có thể cùng peer và chia sẻ giới hạn, nên bổ sung giới hạn tại proxy theo IP đã xác minh. Nếu chạy nhiều instance, dùng limiter chia sẻ hoặc gateway, không dựa vào bộ nhớ từng instance. Restart sẽ reset bộ đếm.

## Tài khoản và phiên

- Mỗi thiết bị có một session ID. Chỉ lưu SHA-256 của refresh token ngẫu nhiên trên server.
- Refresh xoay token bằng cập nhật có điều kiện trong transaction. Token cũ không dùng lại được. Access token mang session ID và được đối chiếu với session còn hiệu lực trên mỗi request.
- Logout online thu hồi phiên hiện tại, vô hiệu hóa access token của phiên đó. Đổi/reset mật khẩu và xóa tài khoản thu hồi toàn bộ phiên.
- Logout trên mobile xóa thông tin đăng nhập ngay, đồng thời thử thu hồi server trong 5 giây. Nếu offline hoặc access token đã hết hạn, không bảo đảm thu hồi server. Token còn trên server hết hạn theo vòng đời phiên, tối đa 7 ngày kể từ lúc phát hành. Mobile không lưu token logout vào hàng đợi để gửi lại.
- Các token kiểu cũ không có session ID không được chấp nhận. Sau cập nhật người dùng cần đăng nhập lại.
- Reset dùng mã ngẫu nhiên, hash, hết hạn sau 10 phút, tối đa 5 lần thử, gửi lại sau 60 giây. Phản hồi yêu cầu reset có nội dung chung.
- Tài khoản Google mới có `passwordEnabled=false`, không dùng reset để tự thêm mật khẩu. Tài khoản cũ cần kiểm tra nguồn đăng nhập khi lập kế hoạch migration schema, không suy đoán nguồn từ chuỗi bcrypt.
- Xóa tài khoản yêu cầu đăng nhập và mã gửi tới email của chính tài khoản, áp dụng cả tài khoản Google. Dữ liệu Orbit bị xóa trong transaction, thông tin liên kết Google bị xóa. Các sự kiện trên Google được giữ nguyên. Mobile chờ ghi cache đã dọn xuống storage. Nếu việc dọn local thất bại, vẫn đăng xuất và hiện thông báo riêng yêu cầu xử lý dữ liệu thiết bị, không báo đã dọn sạch cache.

Email dùng [Resend Send Email API](https://resend.com/docs/api-reference/emails/send-email). Cần xác minh domain gửi và cấu hình key thật để thử phát email. Code đã có adapter, kiểm thử tự động mock dịch vụ gửi nên không chứng minh email thật đã được nhận.

Để thử local, đặt `MAIL_MODE=development` trên profile development/sqlite. Chỉ trong chế độ này mã được in ra console local, không dùng cùng dữ liệu người dùng thật.

## Migration PostgreSQL

`V1__orbit_schema.sql` tạo schema trên database mới; `V2__task_offline_mutations.sql` bổ sung version task và biên nhận đồng bộ; `V3__task_resume_note.sql` thêm điểm dừng tùy chọn, không xóa dữ liệu. Flyway production được bật, `baseline-on-migrate=false`, Hibernate chỉ `validate`. Index WIP=1 và idempotency focus do migration quản lý, initializer local không chạy trong production.

Với PostgreSQL mới, đặt biến môi trường rồi chạy profile production. Flyway chạy trước Hibernate và xác thực schema. Không chạy V1 bằng tay rồi để Flyway chạy lại.

Với PostgreSQL đã có dữ liệu, dừng ở bước khảo sát schema và backup. Không bật baseline tự động, không chạy SQL xóa bảng. So sánh schema, lịch sử Flyway, UUID, timestamp, enum, index và dữ liệu vi phạm trước khi lập migration nâng cấp riêng. V1 hiện không phải script nâng cấp một database Hibernate cũ. Không gán baseline V1 cho schema chưa tương ứng, vì như vậy sẽ bỏ qua các bảng auth mới.

Ngày 13/12/2026 đã bổ sung [công cụ tiếp nhận legacy V1–V3](flyway-legacy-adoption.md),
thử trên nhánh Neon cô lập rồi backup/restore và áp dụng lên nhánh gốc theo lựa
chọn chủ dự án. Bản demo Render chọn `MAIL_MODE=disabled`: quên mật khẩu và xóa
tài khoản bằng email trả 503 rõ ràng; email thật vẫn là gate của release đầy đủ.

SQLite không chạy migration PostgreSQL. Giữ các file database hiện tại nguyên vẹn.

## Backup và restore

### SQLite

Dùng Online Backup API để lấy snapshot nhất quán, bao gồm dữ liệu đã commit trong WAL:

```sh
python3 scripts/backup-sqlite.py backend/orbit-local.sqlite /duong-dan-backup/orbit-YYYYMMDD.sqlite
```

Script mở nguồn ở chế độ chỉ đọc, từ chối ghi đè file đích và kiểm tra integrity. Không sao chép riêng file database khi app đang ghi và bỏ sót WAL.

Thử restore bằng file snapshot riêng:

```sh
ORBIT_SQLITE_PATH=/duong-dan-backup/orbit-YYYYMMDD.sqlite ./mvnw spring-boot:run -Dspring-boot.run.profiles=sqlite
```

Lệnh trên chạy từ `backend`, mở trực tiếp bản sao để thử. Không trỏ vào bản backup duy nhất, nên tạo thêm một bản dùng cho restore test. Muốn thay database thật, dừng backend, tạo backup mới của hiện trạng, rồi thay thế file theo kế hoạch đã kiểm tra. Không thay file trong lúc backend đang mở connection.

### PostgreSQL

Cấu hình connection qua `.pg_service.conf` và `.pgpass` với quyền file phù hợp hoặc secret manager. Không đưa mật khẩu vào lệnh và log.

```sh
pg_dump --dbname=service=orbit-backup --format=custom --file=orbit-YYYYMMDD.dump
pg_restore --dbname=service=orbit-restore-test --no-owner --exit-on-error orbit-YYYYMMDD.dump
```

Service restore phải trỏ tới database rỗng riêng, không trỏ production. Kiểm tra Flyway history, số lượng bản ghi và các luồng đăng nhập/tạo việc/ghi focus sau restore. Lên lịch backup ngoài process backend, có retention, quyền truy cập và kiểm tra khôi phục định kỳ. Tài liệu này không tự thiết lập lịch backup cho server tương lai.

## Sửa việc, status và checklist offline

Sửa nội dung task, chuyển trạng thái và tick checklist được lưu bền vững trên máy trước khi gửi, phân tách theo tài khoản. Giao thức mới dùng version và idempotency key; conflict không tự ghi đè, có lựa chọn giữ thay đổi local hoặc dùng bản server. Bulk thay toàn bộ checklist và quản lý board vẫn cần mạng. Backend/schema V2 cần được triển khai trước mobile mới.

Chi tiết PII, giao thức, migration và kết quả kiểm thử ở [báo cáo 04/12](offline-privacy-hardening-2026-12-04.md). Bộ lọc PII trước Gemini giảm thiểu dữ liệu theo mẫu phổ biến, chưa bảo đảm Zero-PII với mọi văn bản tự do.

## Phiên tập trung offline

- Lưu kết quả bền vững trước khi gửi. Khi lưu thiết bị thất bại, không đánh dấu phiên đã ghi nhận, thông báo giữ app mở để thử lại.
- Hàng đợi chứa owner gồm API base URL và user ID, cùng idempotency key ổn định. Không lưu token trong hàng đợi.
- Tự thử khi app mở, trở lại foreground, đổi phiên đăng nhập và mỗi 15 giây khi app đang hoạt động. Khi không có mạng, backoff tăng dần tới 5 phút.
- Đóng app không chạy đồng bộ nền. Khi mở app lại, timer đã hết được khôi phục vào hàng đợi ngay cả khi người dùng mở Hôm nay trước.
- Logout giữ hàng đợi riêng của tài khoản, chỉ gửi khi đúng tài khoản đăng nhập lại. Xóa tài khoản xóa hàng đợi tương ứng.
- Lỗi 4xx vĩnh viễn được giữ và hiển thị để người dùng kiểm tra, không tự thử vô hạn. Người dùng có thể chủ động thử lại sau khi xử lý nguyên nhân.
- Server khóa user row trước khi kiểm tra key, unique index ngăn bản ghi trùng. XP chỉ được thưởng một lần.
- Client gửi thời điểm bắt đầu, hoàn thành và timezone. Server kiểm tra thời gian hợp lý, không ở tương lai quá 60 giây và kết thúc trong 7 ngày gần đây. Bản ghi cũ hơn vẫn giữ trên thiết bị nhưng cần xử lý riêng, không tự cộng thưởng.
- Streak dùng ngày kết thúc thực tế. Khi đồng bộ phiên cũ, không lùi ngày hoạt động đã ghi nhận mới hơn.
- Giữ tương thích request cũ không có timestamp bằng ngày server nhận. Client mới luôn gửi timestamp.

## Android và kiểm thử

```sh
node mobile/node_modules/typescript/bin/tsc --noEmit -p mobile/tsconfig.json
npm run test:release --prefix mobile
npm run lint --prefix mobile
./backend/mvnw -f backend/pom.xml test
```

ESLint 10 dùng `@eslint/compat` cho plugin Expo. Các chẩn đoán React Compiler về ref/effect/immutability hiện ở mức warning cho UI Animated/effect đang có. Rules of Hooks và các kiểm tra còn lại vẫn hoạt động. Warning không đồng nghĩa đã kiểm chứng hành vi UI trên máy thật.

Kiểm tra PostgreSQL với database test mới hoàn toàn, role `orbit_test`, không có dữ liệu thật:

```sh
./backend/mvnw -f backend/pom.xml -Dtest=AuthLifecycleIntegrationTest,AccountIsolationTest,TaskMutationIntegrationTest \
  -Dorbit.test.postgres-url=jdbc:postgresql://127.0.0.1:55439/orbit_release_test test
```

Đây là test có ghi dữ liệu. Không trỏ tới database dùng chung hoặc production. Dùng database mới cho mỗi lượt vì fixture Google có định danh cố định. Driver, dialect, Flyway và Hibernate validate được bật trong bài test này. Các test khác vẫn có bài chạy SQLite.

EAS đã có profile preview APK và production AAB. Trước khi build, cấu hình EAS project/account và đặt `EXPO_PUBLIC_API_URL` HTTPS trong environment tương ứng. Không dùng URL placeholder để tạo bản phát hành cho người dùng. `app.config.js` từ chối build preview/production khi thiếu URL hợp lệ, API client cũng từ chối fallback localhost ở bản release.

```sh
npx eas-cli build --platform android --profile preview
```

Cần kiểm tra trên thiết bị thật trước beta gồm Gboard nhập tiếng Việt có dấu, cỡ chữ lớn, bàn phím che form, offline lúc timer hết, tắt/mở app, đổi tài khoản, email thật và Google OAuth thật. Export bundle không thay thế build APK có ký hoặc kiểm thử thiết bị thật.

Kết quả kiểm chứng thực tế của đợt này ở [beta-verification-2026-12-02.md](beta-verification-2026-12-02.md).
