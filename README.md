# Orbit

Orbit là ứng dụng quản lý việc cá nhân dành cho người dùng ADHD. Luồng chính đi từ ghi nhanh một việc đến chọn bước vừa sức, bắt đầu tập trung và quay lại đúng bước sau khi mở app lần nữa.

## Tính năng hiện tại

- **Hôm nay và Bảng** giúp ghi nhiều việc, tìm lại việc đang chờ và tiếp tục việc dang dở. Orbit có thể gợi ý một việc theo mức năng lượng và thời gian người dùng chọn.
- **Chia việc thành bước nhỏ** bằng Gemini. Người dùng xem trước, chỉnh sửa và bỏ chọn từng bước trước khi lưu. Khi Gemini không khả dụng, Orbit đưa ra gợi ý dự phòng.
- **Tập trung vào một việc** với checklist và đồng hồ. Orbit giữ bước đang làm và trạng thái đồng hồ qua các lần mở lại app.
- **Ghi việc ngoại tuyến** và đồng bộ lại khi có mạng. Lưu checklist và bắt đầu một phiên tập trung mới cần kết nối backend.
- **Tài khoản riêng** với đăng ký và đăng nhập bằng email. Đăng nhập Google và đồng bộ ngày hẹn hai chiều qua lịch riêng **Orbit Tasks** hoạt động sau khi thiết lập OAuth.
- **Giao diện tiếng Việt và tiếng Anh** với nền xanh đen và họa tiết quỹ đạo xuyên suốt. Ngày hẹn có bộ chọn ngày giờ của thiết bị.

## Chạy trên máy ảo Android

Chuẩn bị JDK 17 trở lên, Node.js, npm, Android SDK và một máy ảo Android có Expo Go. Chạy các lệnh dưới đây từ thư mục gốc của repo, mỗi nhóm trong một cửa sổ Terminal riêng.

**Backend**

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=sqlite
```

Backend lắng nghe tại `127.0.0.1:8080`. Profile này lưu dữ liệu vào `backend/orbit-local.sqlite`. Có thể đặt `ORBIT_SQLITE_PATH` để dùng một file SQLite khác. Kiểm tra backend đang chạy qua endpoint `GET /api/v1/health`.

**Ứng dụng**

```bash
cd mobile
npm ci
npm run start -- --go --localhost --android
```

Ứng dụng Android trên máy ảo mặc định gọi API qua `http://10.0.2.2:8080/api/v1`. Khi thử trên điện thoại thật, dùng `EXPO_PUBLIC_API_URL` để trỏ tới backend mà điện thoại truy cập được và khởi động lại Expo.

### Cấu hình thử nghiệm

- Đặt `JWT_SECRET` thành khóa riêng dài ít nhất 32 byte để giữ phiên đăng nhập sau khi khởi động lại backend. Khi bỏ trống, backend tạo khóa cho lần chạy hiện tại.
- Đặt `GEMINI_API_KEY` trong môi trường backend để bật chia bước bằng Gemini. Biến `GEMINI_MODEL` mặc định là `gemini-3.5-flash-lite`. Khi thiếu khóa hoặc Gemini chưa trả các bước hợp lệ trong 3 giây, Orbit dùng gợi ý dự phòng.
- Có thể chạy backend với `ORBIT_DEMO_ANONYMOUS=true` để thử dưới chế độ khách qua kết nối loopback trực tiếp. Giữ chế độ này tắt khi đưa backend lên mạng hoặc đặt sau proxy.
- Cấu hình riêng có thể lưu trong `backend/application-secret.yml`. Git bỏ qua file này.

### Kiểm tra

```bash
(cd backend && ./mvnw test)
(cd mobile && node ./node_modules/typescript/bin/tsc --noEmit)
(cd mobile && npx expo export --platform android)
```

## Mã nguồn và tài liệu

| Thành phần | Nội dung |
| --- | --- |
| [`mobile/`](mobile/) | React Native, Expo và TypeScript. Zustand quản lý trạng thái, AsyncStorage lưu bộ nhớ đệm việc, SecureStore lưu phiên đăng nhập trên thiết bị. |
| [`backend/`](backend/) | Spring Boot 3, Spring Security, JWT và Spring Data JPA. SQLite dùng cho profile chạy cục bộ, PostgreSQL có cấu hình riêng. Backend gọi Gemini và Google Calendar. |
| [`docs/`](docs/) | Tài liệu yêu cầu, thiết kế, kiến trúc và nhật ký phát triển. |

- [Tóm tắt đề tài](docs/prd/01_PROJECT_BRIEF.md), [yêu cầu sản phẩm](docs/prd/02_PRD.md) và [tiêu chí nghiệm thu](docs/prd/03_USER_STORIES_AC.md)
- [Kiến trúc](docs/architecture/01_SYSTEM_ARCHITECTURE.md), [tổng quan mã nguồn](docs/codebase-summary.md) và [quy chuẩn mã](docs/code-standards.md)
- [Luồng thao tác](docs/design/01_USER_FLOWS.md), [wireframe](docs/design/02_WIREFRAMES_AND_PROTOTYPE.md) và [đánh giá trợ năng](docs/design/03_AI_DESIGN_REVIEW.md)
- [Quy tắc làm việc trong repo](AGENTS.md). Commit dùng tiền tố Conventional Commits như `feat:`, `fix:` và `docs:`.

## Đăng nhập Google và đồng bộ Google Calendar

Tạo OAuth client loại **Web application** trong Google Cloud và bật **Google Calendar API**.
Trong cấu hình OAuth, đăng ký URI chuyển hướng trỏ đến `/api/v1/google/callback`
của backend. URI phải khớp chính xác với `GOOGLE_REDIRECT_URI`. Với điện thoại thật,
dùng địa chỉ HTTPS của backend. Để thử trên máy ảo Android cùng máy phát triển,
có thể dùng `http://localhost:8080/api/v1/google/callback` và
`adb reverse tcp:8080 tcp:8080` để trình duyệt trên máy ảo truy cập được địa chỉ đó.
Nếu dự án Google ở chế độ Testing, thêm tài khoản Google dùng thử vào danh sách test users.

Đặt các biến sau trong môi trường **backend** rồi khởi động lại với profile SQLite.

| Biến | Giá trị |
| --- | --- |
| `GOOGLE_CLIENT_ID` | Client ID của OAuth client loại Web application |
| `GOOGLE_CLIENT_SECRET` | Client secret của OAuth client |
| `GOOGLE_REDIRECT_URI` | URI chuyển hướng đã đăng ký |
| `GOOGLE_CALENDAR_ENCRYPTION_KEY` | Chuỗi Base64 của 32 byte, có thể tạo bằng `openssl rand -base64 32` |

Giữ khóa mã hóa ổn định qua các lần khởi động để Orbit đọc được các kết nối đã lưu.
Đăng nhập Google chỉ xin quyền nhận dạng. Nếu email đã có tài khoản Orbit, đăng
nhập bằng mật khẩu rồi vào **Cài đặt → Tài khoản → Liên kết đăng nhập Google**.

Để thử đồng bộ, chọn **Kết nối Google Calendar** trong cùng mục cài đặt. Hoàn tất
trên trình duyệt rồi quay lại Orbit. Tạo một việc và đặt **Ngày hẹn** trong mục
**Chỉnh sửa việc**. Chọn **Đồng bộ ngay** để thấy sự kiện trên lịch **Orbit Tasks**.
Dời giờ sự kiện trong Google Calendar, chọn **Đồng bộ ngay** lần nữa và xem ngày hẹn
đã cập nhật trên Orbit. Thời điểm kết thúc sự kiện là ngày hẹn của việc. Trạng thái
công việc do Orbit quản lý. Khi cả hai bên sửa ngày hẹn, thay đổi mới hơn được ưu tiên.

Backend tự kiểm tra đồng bộ mỗi 60 giây theo mặc định. App tải lại việc khi quay
về từ nền hoặc sau khi nhấn đồng bộ. Orbit chỉ quản lý sự kiện do mình tạo trong
lịch riêng. Sự kiện tạo trực tiếp trong Google Calendar không tự thành việc trong Orbit.
Khi ngắt kết nối, Orbit dừng đồng bộ và giữ các sự kiện hiện có trên lịch Google.

- [Cấu hình OAuth cho máy chủ](https://developers.google.com/identity/protocols/oauth2/web-server)
- [Quyền truy cập Google Calendar](https://developers.google.com/workspace/calendar/api/auth)
