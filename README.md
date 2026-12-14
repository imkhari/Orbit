# 🌌 Orbit — Intelligent Task Orchestrator for ADHD Minds

<p align="center">
  <strong>Ứng dụng quản lý việc cá nhân giúp người dùng ADHD tìm và bắt đầu bước tiếp theo.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Status-MVP-38BDF8?style=for-the-badge" alt="Trạng thái MVP" />
  <img src="https://img.shields.io/badge/Mobile-React%20Native%20%7C%20Expo-61DAFB?style=for-the-badge&amp;logo=react&amp;logoColor=black" alt="React Native và Expo" />
  <img src="https://img.shields.io/badge/Backend-Spring%20Boot%203-6DB33F?style=for-the-badge&amp;logo=springboot&amp;logoColor=white" alt="Spring Boot 3" />
  <img src="https://img.shields.io/badge/Local%20DB-SQLite-3B82F6?style=for-the-badge&amp;logo=sqlite&amp;logoColor=white" alt="SQLite cục bộ" />
  <img src="https://img.shields.io/badge/AI-Gemini-8AB4F8?style=for-the-badge&amp;logo=googlegemini&amp;logoColor=white" alt="Google Gemini" />
</p>

<p align="center">
  <a href="#tinh-nang">Tính năng</a> ·
  <a href="#giao-dien">Giao diện</a> ·
  <a href="#video-demo">Video demo</a> ·
  <a href="#kien-truc">Kiến trúc</a> ·
  <a href="#chay-du-an">Chạy dự án</a> ·
  <a href="#google">Thiết lập Google</a> ·
  <a href="#tai-lieu">Tài liệu</a>
</p>

---

<a id="tinh-nang"></a>

## 📌 Tổng quan sản phẩm

**Orbit** là ứng dụng quản lý việc cá nhân dành cho người dùng ADHD. Màn **Hôm nay** đưa hành động tiếp theo lên trước để người dùng có thể ghi việc, chọn một bước vừa sức hoặc tiếp tục việc đang dở.

| | Tính năng | Trải nghiệm |
| --- | --- | --- |
| ⚡ | **Ghi nhanh** | Nhập tên việc trên **Hôm nay** hoặc **Bảng**. Việc ghi ngoại tuyến được lưu trên thiết bị và đồng bộ khi có mạng. |
| 🧩 | **Chia bước với Gemini** | Xem trước, chỉnh sửa và bỏ chọn từng bước trước khi lưu. Orbit đưa ra gợi ý dự phòng nếu Gemini không khả dụng. |
| 🪜 | **Bước này vẫn khó** | Chọn lý do khó bắt đầu, xem và sửa các bước dễ hơn trước khi thay đúng bước đang chọn. |
| 📍 | **Ghi điểm dừng** | Lưu tùy chọn “lần tới bắt đầu từ…” trên việc để tiếp tục sau gián đoạn; hỗ trợ hàng đợi offline. |
| 🌱 | **Tiến bộ tuần** | Xem số bước hiện đang hoàn thành trong tuần; bỏ tick hoặc xóa bước sẽ điều chỉnh số liệu. |
| 🧭 | **Gợi ý theo năng lượng** | Chọn mức năng lượng và thời gian hiện có để tìm một việc vừa sức. |
| 🎯 | **Tập trung vào một việc** | Một việc **Đang làm** tại một thời điểm. Checklist và đồng hồ giúp quay lại đúng bước sau khi mở app. |
| 📅 | **Ngày hẹn và Google Calendar** | Chọn ngày giờ trong app. Sau khi thiết lập OAuth, Orbit đồng bộ ngày hẹn hai chiều với lịch riêng **Orbit Tasks**. |
| 🌌 | **Giao diện Việt và Anh** | Đổi ngôn ngữ trong app. Nền xanh đen và họa tiết quỹ đạo được dùng xuyên suốt các màn. |

> Orbit hỗ trợ đăng ký và đăng nhập bằng email. Đăng nhập Google và Calendar cần cấu hình OAuth riêng. Thay toàn bộ checklist và quản lý bảng cần kết nối backend; các thao tác task chính có hàng đợi offline theo phạm vi trong PRD.

---

<a id="giao-dien"></a>

## 🎨 Giao diện Orbit

Ảnh chụp trên Android bằng tiếng Việt, với cùng một việc mẫu trong ba màn chính.

| Hôm nay | Chia bước | Tập trung |
| :---: | :---: | :---: |
| <a href="docs/screenshots/today.png"><img src="docs/screenshots/today.png" width="220" alt="Màn Hôm nay hiển thị bước đang làm và nút Tiếp tục" /></a> | <a href="docs/screenshots/breakdown.png"><img src="docs/screenshots/breakdown.png" width="220" alt="Màn Chia bước hiển thị bước đầu tiên và danh sách bước có thể chỉnh sửa" /></a> | <a href="docs/screenshots/focus.png"><img src="docs/screenshots/focus.png" width="220" alt="Màn Tập trung hiển thị bước hiện tại, đồng hồ và checklist" /></a> |
| Xem bước đang dở và quay lại bằng **Tiếp tục**. | Chọn hoặc sửa gợi ý trước khi bắt đầu. | Theo dõi thời gian và đánh dấu từng bước đã xong. |

<a id="video-demo"></a>

### ▶️ Video demo

**[Xem hoặc tải video demo Orbit (MP4, 1 phút 25 giây)](https://github.com/imkhari/Orbit/releases/download/v1.0.1-beta.1/Orbit-1.0.1-demo.mp4)**

Quay từ APK 1.0.1 trên Android Emulator. Video minh họa luồng ghi việc, chia bước, tập trung, hoàn thành bước đầu, lưu điểm dừng và xem tiến bộ tuần.

---

<a id="kien-truc"></a>

## 🏛️ Kiến trúc hệ thống

```mermaid
flowchart LR
    subgraph Mobile["Mobile · React Native + Expo"]
        UI["Hôm nay · Bảng · Tập trung"] <--> State["Zustand"]
        State <--> Cache["AsyncStorage · Việc và phiên tập trung"]
        State <--> Session["SecureStore · Phiên đăng nhập"]
    end

    subgraph Server["Backend · Spring Boot 3"]
        API["REST API · Spring Security + JWT"] --> Services["Service layer"]
        Services --> JPA["Spring Data JPA"]
        JPA --> DB[("SQLite cục bộ / PostgreSQL")]
    end

    State <-->|REST + JWT| API
    Services --> Gemini["Gemini · Chia bước"]
    Services <--> Google["Google OAuth + Calendar API"]
```

### 🛠️ Công nghệ

| Thành phần | Công nghệ |
| --- | --- |
| Mobile | React Native, Expo, TypeScript, Zustand |
| Backend | Java 17+, Spring Boot 3, Spring Data JPA |
| Xác thực | Spring Security, JWT và Google OAuth |
| Dữ liệu | SQLite cho local; Neon PostgreSQL cho bản deploy, backend chạy trên Render. |
| Tích hợp | Gemini GenerateContent API và Google Calendar API |

<a id="chay-du-an"></a>

## 🚀 Chạy trên máy ảo Android

Chuẩn bị JDK 17 trở lên, Node.js **22.23.3** (được ghi trong `.nvmrc`), npm, Android SDK và một máy ảo Android có Expo Go tương thích SDK 58. Không cần Docker, PostgreSQL hay key Gemini để chạy local. Chạy các lệnh dưới đây từ thư mục gốc của repo, mỗi nhóm trong một cửa sổ Terminal riêng. Lần đầu cần Internet để tải dependencies Maven/npm.

Nếu dùng nvm, chạy `nvm install` rồi `nvm use` tại thư mục gốc.

**Backend**

```bash
bash scripts/run-backend-local.sh
```

Backend lắng nghe tại `127.0.0.1:8080`, lưu dữ liệu vào `backend/orbit-local.sqlite`. Script ưu tiên URL, driver và dialect SQLite bằng tham số dòng lệnh, tránh file cấu hình riêng chuyển nhầm sang PostgreSQL. Script dành cho local và không xóa dữ liệu cũ. Google/Gemini và JWT vẫn dùng cấu hình riêng hiện có nếu đã thiết lập.

Kiểm tra trong Terminal khác:

```bash
curl --fail http://127.0.0.1:8080/api/v1/health
```

Response cần có `"status":"UP"`. Nếu cổng đã được dùng, dừng backend cũ hoặc chạy `ORBIT_LOCAL_PORT=8090 bash scripts/run-backend-local.sh`; khi đó mobile cần URL API dùng đúng cổng. Có thể đặt `ORBIT_SQLITE_PATH` để dùng file khác; đường dẫn tương đối tính từ `backend/`.

**Ứng dụng**

```bash
cd mobile
npm ci
npm run start -- --go --localhost --android
```

Ứng dụng Android trên máy ảo mặc định gọi API qua `http://10.0.2.2:8080/api/v1`. Khi thử trên điện thoại thật, dùng `EXPO_PUBLIC_API_URL` để trỏ tới backend mà điện thoại truy cập được và khởi động lại Expo.

### Cấu hình thử nghiệm

[Kiểm chứng Gemini với deadline5 giây](docs/gemini-5s-verification-2026-12-05.md).

- Đặt `JWT_SECRET` thành khóa riêng dài ít nhất 32 byte để giữ phiên đăng nhập sau khi khởi động lại backend. Khi bỏ trống, backend tạo khóa cho lần chạy hiện tại.
- Đặt `GEMINI_API_KEY` trong môi trường backend để bật chia bước bằng Gemini. Biến `GEMINI_MODEL` mặc định là `gemini-3.5-flash-lite`; `GEMINI_TIMEOUT_MS` mặc định `5000` và bị chặn tối đa 5 giây, kể cả retry. Mobile dành 6 giây cho transport để không hủy trước response backend. Khi thiếu khóa hoặc Gemini chưa trả các bước hợp lệ trong 5 giây, Orbit dùng gợi ý dự phòng.
- Có thể chạy backend với `ORBIT_DEMO_ANONYMOUS=true` để thử dưới chế độ khách qua kết nối loopback trực tiếp. Giữ chế độ này tắt khi đưa backend lên mạng hoặc đặt sau proxy.
- Cấu hình riêng có thể lưu trong `backend/application-secret.yml`. Git bỏ qua file này.
- Backend **không tự đọc `.env`**. Nếu muốn cấu hình bằng biến môi trường, từ thư mục gốc chạy:

  ```bash
  cp backend/.env.example backend/.env # chỉ thực hiện nếu chưa có .env
  # Mở backend/.env để điền các giá trị tùy chọn, sau đó:
  cd backend
  set -a
  source .env
  set +a
  cd ..
  bash scripts/run-backend-local.sh
  ```

  Nếu file `application-secret.yml` đang gán trực tiếp cùng một thuộc tính, hãy bỏ giá trị trùng hoặc dùng placeholder `${GEMINI_API_KEY:demo_key}` / `${JWT_SECRET:}` trong file đó để nhận biến môi trường. Không commit khóa thật.
- `mobile/.env` được Expo tự đọc; mẫu `mobile/.env.example` không ghi đè địa chỉ mặc định của máy ảo. Sau khi đổi URL, khởi động lại Expo bằng `npm run start -- --clear`. Không lưu key Gemini hoặc JWT vào biến `EXPO_PUBLIC_*`.
- Script local dùng chế độ email `development`: mã đặt lại mật khẩu được ghi trong log backend để thử trên máy cá nhân, không gửi email thật. Bản demo production chọn `MAIL_MODE=disabled`: quên mật khẩu/xóa tài khoản bằng email báo chưa khả dụng. Release đầy đủ dùng `MAIL_MODE=resend` và dịch vụ email thật; không dùng development ở public host.

### Kiểm tra

```bash
(cd backend && ./mvnw test)
(cd mobile && npm run test:release)
(cd mobile && npm run typecheck)
(cd mobile && npm run lint)
(cd mobile && npx expo export --platform android)
```

### CI tự động

[Orbit CI](.github/workflows/ci.yml) chạy khi push lên bất kỳ nhánh nào, mở/cập nhật pull request hoặc chạy thủ công trong GitHub → Actions → Orbit CI. Ba job kiểm tra độc lập:

- **Backend:** Java 17, Maven Wrapper, toàn bộ tests (SQLite tạm và provider AI giả lập, không cần database bên ngoài hay secret).
- **Mobile:** Node theo `.nvmrc`, `npm ci`, tests, TypeScript và ESLint. Lỗi lint làm job thất bại; các cảnh báo hiện có vẫn được hiển thị.

Job **Backend container** kiểm thử tiếp nhận schema cũ vào Flyway, build Docker image Java 17 và kiểm tra health/auth/task với profile production trên PostgreSQL tạm. Chế độ demo tắt email được kiểm tra trả 503 cho reset/delete; CI không kiểm chứng gửi email thật.

CI này chưa build APK, deploy công khai hoặc thay thế nghiệm thu trên điện thoại thật. Kết quả Actions chỉ xuất hiện sau khi workflow được đẩy lên GitHub.

<a id="google"></a>

## 📅 Đăng nhập Google và đồng bộ Google Calendar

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

Đã kiểm chứng OAuth và đồng bộ Calendar hai chiều với Google thật ngày 13/12/2026
qua API Orbit và giao diện Google Calendar; chủ dự án xác nhận luồng kết nối Android.
Xem [báo cáo và giới hạn nghiệm thu](docs/google-calendar-verification-2026-12-13.md).
Cập nhật 14/12: [Render OAuth/Calendar thật và APK 1.0.1](docs/provider-release-verification-2026-12-14.md) đã có bằng chứng riêng; chưa nghiệm thu toàn vòng OAuth trong APK và điện thoại thật.

- [Cấu hình OAuth cho máy chủ](https://developers.google.com/identity/protocols/oauth2/web-server)
- [Quyền truy cập Google Calendar](https://developers.google.com/workspace/calendar/api/auth)

---

<a id="tai-lieu"></a>

## 📚 Mã nguồn và tài liệu

```text
Orbit/
├── mobile/           # Màn hình, thành phần giao diện và trạng thái ứng dụng
│   ├── src/ui/       # Màu, ngôn ngữ và họa tiết quỹ đạo
│   └── assets/       # Icon ứng dụng và splash
├── backend/          # REST API, tài khoản, công việc và tích hợp Google
├── docs/             # Yêu cầu, thiết kế, kiến trúc và nhật ký phát triển
└── AGENTS.md         # Quy tắc làm việc trong repo
```

| Nhóm | Tài liệu |
| --- | --- |
| Sản phẩm | [Đề tài ban đầu](docs/prd/01_PROJECT_BRIEF.md) · [PRD](docs/prd/02_PRD.md) · [Tiêu chí nghiệm thu](docs/prd/03_USER_STORIES_AC.md) |
| Kỹ thuật | [Kiến trúc](docs/architecture/01_SYSTEM_ARCHITECTURE.md) · [Quyết định công nghệ 05/12](docs/architecture/02_IMPLEMENTATION_DECISIONS_2026-12-05.md) · [Tổng quan mã nguồn](docs/codebase-summary.md) · [Quy chuẩn mã](docs/code-standards.md) |
| Thiết kế | [Luồng thao tác](docs/design/01_USER_FLOWS.md) · [Wireframe](docs/design/02_WIREFRAMES_AND_PROTOTYPE.md) · [Đánh giá trợ năng](docs/design/03_AI_DESIGN_REVIEW.md) |
| Phạm vi hiện tại | [PRD 3.0.1](docs/prd/02_PRD.md) · [AC 3.0.1 và checklist Android](docs/prd/03_USER_STORIES_AC.md) · [Chốt phạm vi](docs/verification-current-scope-2026-12-05.md) · [Kiểm thử Android/offline/Gemini](docs/priorities-verification-2026-12-05.md) |
| Đối chiếu yêu cầu | [Ma trận PRD, chức năng và bằng chứng ngày 04/12/2026](docs/requirements-traceability-2026-12-04.md) |
| Đóng góp | [Quy tắc làm việc](AGENTS.md) · [Nhật ký phát triển](docs/) |

Commit dùng tiền tố Conventional Commits như `feat:`, `fix:` và `docs:`.

### Chuẩn bị beta

Xem [báo cáo chuẩn bị bản nộp 13/12/2026](docs/release-readiness-2026-12-13.md),
[prompt triển khai](docs/release-preparation-prompt.md) và
[hướng dẫn backend HTTPS, APK, nghiệm thu và video](docs/release-handoff.md).
Đã có APK preview đã ký và [video demo](#video-demo). **Nghiệm thu điện thoại thật còn chờ.** Xem [kết quả provider/APK 14/12](docs/provider-release-verification-2026-12-14.md).

Xem [báo cáo micro-step, PII và offline ngày 04/12](docs/offline-privacy-hardening-2026-12-04.md) và [hướng dẫn tài khoản, môi trường, migration, backup và đồng bộ phiên tập trung](docs/beta-readiness.md). Chốt môi trường: SQLite local, Neon PostgreSQL cho bản deploy và Render chạy backend; không tự sao chép dữ liệu local lên cloud. Xem [hướng dẫn Render/Neon](docs/render-deployment.md).

Backend demo đã Live: [health HTTPS](https://orbit-api-qxaz.onrender.com/api/v1/health), API base `https://orbit-api-qxaz.onrender.com/api/v1`. Đây là API, chưa có trang web tại `/`. Gemini thật đã đạt 3/3 lượt cuối (1544/871/1295 ms, `isFallback=false`); Google sign-in và Calendar hai chiều đã kiểm chứng qua browser/API thật. Email vẫn tắt cho demo, Google ở Testing; kiểm thử OAuth toàn vòng trên APK còn chờ. Xem [bằng chứng và giới hạn](docs/provider-release-verification-2026-12-14.md).

📱 **[Tải APK Orbit 1.0.1 beta](https://github.com/imkhari/Orbit/releases/download/v1.0.1-beta.1/Orbit-1.0.1-preview-6ecfeb8.apk)** — bản preview đã ký và trỏ Render, chưa phải stable release. [Hash APK, hướng dẫn cài và giới hạn](docs/apk-preview-verification-2026-12-14.md). Render Free có thể cần chờ thức lại khi mở app sau thời gian không dùng.

🏷️ **[GitHub prerelease v1.0.1-beta.1](https://github.com/imkhari/Orbit/releases/tag/v1.0.1-beta.1)** có APK, checksum và video demo. Tag khớp source APK `6ecfeb8`. PR [#12](https://github.com/imkhari/Orbit/pull/12) đã merge vào main. [CI của bản bàn giao](https://github.com/imkhari/Orbit/actions/runs/49215466077).
