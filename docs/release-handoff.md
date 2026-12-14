# Orbit — bàn giao triển khai và nghiệm thu bản nộp

Trạng thái provider/APK hiện tại: [báo cáo 14/12/2026](provider-release-verification-2026-12-14.md).
Báo cáo 13/12 giữ làm lịch sử kiểm chứng.
Đây là hướng dẫn các bước còn lại, không phải chứng nhận đã release.

## Backend dùng độc lập

Backend demo đã Live tại **https://orbit-api-qxaz.onrender.com/api/v1**; health
HTTPS đã trả UP. Xem [bằng chứng và giới hạn](render-deployment-verification-2026-12-13.md)
và [Docker/env](render-deployment.md). EAS preview đã trỏ Render; APK 1.0.1 build
`2eb484a0-33df-4454-8796-cd4ce8656fea` đã hoàn tất và kiểm tra chữ ký/URL.
Xem [APK và hướng dẫn cài](apk-preview-verification-2026-12-14.md); chưa nghiệm thu máy thật.

Đã chốt Render chạy Java 17+/HTTPS, giữ Neon PostgreSQL cho bản deploy.
Không dùng file SQLite cá nhân cho deployment hoặc thử migration.

```bash
cd backend
./mvnw --batch-mode --no-transfer-progress verify
java -jar target/orbit-backend-1.0.0-SNAPSHOT.jar --server.port=8080
```

Lệnh Java chỉ chạy production khi môi trường đã có `SPRING_PROFILES_ACTIVE=production`.
Đặt env trong secret manager của host theo
[mẫu production](../backend/.env.production.example) và [hướng dẫn beta](beta-readiness.md).
Host cấp port khác thì truyền port đó vào `--server.port` và cấu hình reverse proxy.

Kiểm tra DB_URL/JDBC PostgreSQL, DB_USERNAME/DB_PASSWORD, JWT_SECRET ổn định.
Bản demo hiện được chủ dự án chọn `MAIL_MODE=disabled`; reset/xóa tài khoản bằng
email báo chưa khả dụng. Release đầy đủ cần `MAIL_MODE=resend` cùng
MAIL_API_KEY/MAIL_FROM thật. Không bật MAIL_MODE=development ở public host.
Gemini tùy chọn, thiếu key vẫn fallback. Giữ Google ở trạng thái tắt nếu chưa cấu hình.
Healthcheck `/api/v1/health` phải trả HTTP 200; log không lộ SQL hoặc mã reset.
Flyway V1–V3 áp dụng lên database rỗng. Neon gốc đã được baseline V3 sau backup,
restore thử và nghiệm thu nhánh riêng; [quy trình](flyway-legacy-adoption.md).
Đã kiểm tra production trên Render với Neon thật: Flyway up-to-date, Hibernate
validate, health HTTPS 200, email disabled trả 503. Cập nhật 14/12: Gemini thật
và Google/Calendar đã kiểm chứng trên Render qua browser/API theo báo cáo mới;
OAuth toàn vòng trong APK chưa nghiệm thu.

Khi bật Google: callback là `https://<backend>/api/v1/google/callback`, khớp Google
Cloud; bật GOOGLE_CALENDAR_ENABLED và khóa mã hóa 32 byte ổn định.
Không đổi key của connection đang lưu. Xem [nghiệm thu Google local](google-calendar-verification-2026-12-13.md).

## Expo và APK

Project đã tạo trong phiên làm việc 13/12/2026:
[@imkharis-team/orbit-adhd](https://expo.dev/accounts/imkharis-team/projects/orbit-adhd),
ID `72726268-c9e6-4c6d-983a-811e438d4987`. `mobile/app.json` đã liên kết owner/projectId;
không cần tạo project thứ hai. Đăng nhập website không tự đăng nhập EAS CLI trên máy.
Đã hoàn tất device login EAS CLI với username `imkhari` trong phiên này; không
lưu token hoặc mã đăng nhập vào repo.

Với bản clone chưa liên kết, tạo tài khoản tại https://expo.dev/signup. Từ mobile:

```bash
npx eas-cli login
npx eas-cli init
```

Đăng nhập và cấu hình project bằng tài khoản chủ dự án. Không gửi mật khẩu/token
trong chat. Sau init kiểm tra phần extra.eas.projectId trong cấu hình và commit
đúng thay đổi nhận diện project. Trong EAS environment `preview`, đặt
`EXPO_PUBLIC_API_URL=https://<backend>/api/v1` bằng URL thật đã kiểm tra health.
Đây là URL công khai; không đưa Gemini/client secret/JWT vào EXPO_PUBLIC_*.
Project hiện đã đặt preview thành `https://orbit-api-qxaz.onrender.com/api/v1`;
chưa đổi môi trường production AAB hoặc cấu hình local.

```bash
npx eas-cli build --platform android --profile preview
```

Profile preview tạo APK theo [hướng dẫn Expo](https://docs.expo.dev/build-reference/apk/).
Không build với URL giả; không dùng cổng localhost/10.0.2.2 cho APK phát độc lập.
Khi có artifact, kiểm tra chữ ký bằng apksigner của Android SDK, cài lên máy thật
và ghi hash:

```bash
shasum -a 256 /duong-dan/Orbit.apk
```

## Phiếu nghiệm thu thiết bị thật

Ghi thiết bị/Android, commit, build ID/hash APK, API URL và ngày thử.
Mỗi dòng cần kết quả thực tế và ghi chú; APK đã có, các ca trên **điện thoại thật** vẫn chờ chủ dự án nghiệm thu.

| ID | Ca thử | Kết quả cần có | Trạng thái |
| --- | --- | --- | --- |
| R-01 | Email input sai/đăng ký/đăng nhập | Validation rõ; register về login; tài khoản tách biệt | Chưa thử APK |
| R-02 | Nhập ≥2 việc có dấu, sửa và mở lại | Không mất dấu, không ghi đè, tìm lại được | Chưa thử APK |
| R-03 | Chia bước, sửa/bỏ chọn/hủy/duyệt | Hủy không lưu checklist; duyệt đúng nội dung | Chưa thử APK |
| R-04 | Bước vẫn khó | Preview và chỉnh sửa, chỉ thay bước được chọn | Chưa thử APK |
| R-05 | Focus/pause/resume/WIP=1 | Không có hai việc Doing; timer/checklist đúng | Chưa thử APK |
| R-06 | Offline edit/status/tick, đóng hẳn và mở lại | Ý định còn; reconnect sync đúng, không thưởng lặp | Chưa thử APK |
| R-07 | Đổi account khi có pending/conflict | Không lẫn task, token hoặc hàng đợi | Chưa thử APK |
| R-08 | Bấm nhanh âm thanh, đổi loại rồi dừng | Chỉ một luồng phát; dừng sạch | Chưa thử APK |
| R-09 | Board cap5, archive/delete/cancel | Đúng ownership, giới hạn và xác nhận | Chưa thử APK |
| R-10 | Google login/Calendar hai chiều/reopen | Giữ session, sync đúng, không trùng sự kiện | Chưa thử APK |
| R-11 | Font lớn/bàn phím/loading/error | Đọc và chạm CTA được, không kẹt màn | Chưa thử APK |
| R-12 | Điểm dừng và tiến bộ tuần | Note giữ đúng task/account; số tuần đúng phạm vi | Chưa thử APK |

## Kịch bản video 3–5 phút

**Chưa có video.** [Script quay thủ công và blocker công cụ](orbit-demo-recording-2026-12-14.md).

| Mốc | Nội dung |
| --- | --- |
| 00:00–00:25 | Nêu vấn đề khó bắt đầu/quên điểm dừng; giới thiệu Hôm nay |
| 00:25–01:10 | Ghi hai việc tiếng Việt, chia bước, chỉnh và duyệt |
| 01:10–02:00 | Bắt đầu một bước, pause/resume, Bước này vẫn khó |
| 02:00–02:45 | Ghi điểm dừng; hoàn thành bước; xem tiến bộ tuần |
| 02:45–03:30 | Ngắt mạng, sửa/tick; mở lại và đồng bộ; không tạo dữ liệu trùng |
| 03:30–04:30 | Google Calendar hai chiều, giải thích deadline là giờ kết thúc |
| 04:30–05:00 | Trỏ tới CI, báo cáo, link APK và giới hạn còn lại |

Dùng tài khoản QA; không quay màn nhập mật khẩu, Google consent có email hoặc
Google Cloud secrets. Ghi rõ nếu đoạn nào dùng emulator, fallback hoặc cần mạng.

## Prerelease đã tạo — chưa nghiệm thu thiết bị thật

- [GitHub prerelease `v1.0.1-beta.1`](https://github.com/imkhari/Orbit/releases/tag/v1.0.1-beta.1) đã có APK và checksum.
- PR #12 đã merge vào main; xem SHA và CI trong báo cáo provider 14/12.
- Source APK đã kiểm chứng: `6ecfeb81e0829ef962b751521e02543d8e9a33a0`; CI source xanh.
  Tag phải trỏ đúng source APK; docs mới trên dev/main có thể là commit hậu duệ.
- APK: gắn artifact thật, SHA-256 và API URL thực tế.
- Demo: gắn video thật; chưa có thì ghi chưa có.
- Đính kèm báo cáo và phiếu R-01–R-12 đã điền.
- Ghi giới hạn Google Testing/token, email và offline board/bulk.
- Merge main/tag chỉ sau khi kiểm chứng; không dùng release stable để che gate còn thiếu.
