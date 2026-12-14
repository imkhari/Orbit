# Orbit 1.0.1 preview — provider và APK, 14/12/2026

Bản demo dùng backend Render/Neon thật. Đây là báo cáo kiểm chứng có giới hạn,
không phải chứng nhận production hoặc nghiệm thu điện thoại thật.

## Mã nguồn và artifact

| Thuộc tính | Giá trị |
| --- | --- |
| Backend/API | https://orbit-api-qxaz.onrender.com/api/v1 |
| Health | https://orbit-api-qxaz.onrender.com/api/v1/health |
| Source runtime/APK | `6ecfeb81e0829ef962b751521e02543d8e9a33a0` |
| Render deploy Live | `dep-dcfe34ugekts73apl920` |
| EAS build FINISHED | `2eb484a0-33df-4454-8796-cd4ce8656fea` |
| App | 1.0.1, versionCode 2, `com.orbit.adhd` |
| Kích thước APK | 92.252.725 bytes |
| SHA-256 | `3959b88107b66671eeb32cf5fe04b0ce70cfee20b218336339f2066a74d0b77a` |

[Trang build](https://expo.dev/accounts/imkharis-team/projects/orbit-adhd/builds/2eb484a0-33df-4454-8796-cd4ce8656fea)
· [Tải APK](https://expo.dev/artifacts/eas/ramPGBiFaep17TA2UxIr6ZsuZGpfiIbqV9KpEQXNuLc.apk)
· [CI source xanh](https://github.com/imkhari/Orbit/actions/runs/49144294249)
· [Kết quả đã loại thông tin cá nhân](test-evidence/provider-release-2026-12-14/result.json).

APK local: `dist/release/Orbit-1.0.1-preview-6ecfeb8.apk`, cùng file `.apk.sha256`.
EAS ghi artifact hết hạn **28/12/2026 lúc 01:05:42 giờ Việt Nam**; giữ bản local
và dùng [APK/checksum trên GitHub prerelease](https://github.com/imkhari/Orbit/releases/tag/v1.0.1-beta.1); không coi EAS là lưu trữ vĩnh viễn.

## Gemini thật trên Render

Credential cũ trả `API_KEY_INVALID`. Sau khi chủ dự án cập nhật khóa mới, đã
chuyển đúng key/model cần thiết sang Render và redeploy. Không upload toàn bộ
secret file. Không thay DB, JWT hoặc khóa mã hóa Calendar.

Model thực tế: `gemini-3.5-flash-lite`. Chuỗi cuối gồm ba task khác nhau:

| Task | Ngôn ngữ | Thời gian HTTP quan sát | isFallback | Preview chưa lưu checklist |
| --- | --- | --- | --- | --- |
| Ôn 10 từ vựng tiếng Hàn | vi | 1544 ms | false | Đạt |
| Prepare a five-slide presentation about recycling | en | 871 ms | false | Đạt |
| Dọn bàn học | vi | 1295 ms | false | Đạt |

Cả ba trả ba bước phù hợp nội dung/ngôn ngữ, bước đầu 2 phút, mọi bước ≤20 phút.
Kết quả này là **3/3 thành công, 0 fallback trong chuỗi cuối**, không phải P95,
quota hay bằng chứng ổn định dài hạn. Lượt thật đầu tiên trước chuỗi này mất
4472 ms và thành công. Các lượt dùng key cũ đã fallback, không được tính là AI thật.

Giữ tổng deadline 5000 ms kể cả retry, lọc PII và schema/parser hiện tại.
`AIServiceTest` kiểm tra cô lập lỗi provider, timeout, fallback và dữ liệu đầu vào;
không cố tình làm hỏng key production. Bộ lọc PII theo mẫu không bảo đảm Zero-PII
cho mọi văn bản tự do.

## Google OAuth và Calendar thật

Callback HTTPS đã thêm vào đúng OAuth web client, giữ URI localhost:
`https://orbit-api-qxaz.onrender.com/api/v1/google/callback`.
Google vẫn ở **Testing**, chỉ tài khoản được cho phép dùng thử. Scope Calendar
là `calendar.app.created`, chỉ lịch riêng do ứng dụng tạo; không tăng scope.

| Luồng | Kết quả / phạm vi |
| --- | --- |
| Google sign-in → Render callback → finish | Đã cấp session thật qua browser + API |
| Email đã có mật khẩu → liên kết Google | Regression provider mock đạt; chưa nghiệm thu trường hợp ban đầu này trên Render/APK |
| Kết nối Calendar | Google consent thật, `connected=true`, `requiresReconnect=false`, sync thành công |
| Ngắt Calendar | API trả `connected=false` trên riêng tài khoản QA; không xóa lịch/sự kiện |
| Kết nối lại | Consent thật hoàn tất; connected=true, requiresReconnect=false và sync thành công |
| Orbit → Google | Tạo QA và deadline 08:00 UTC; Google hiển thị đúng một event |
| Google → Orbit | Sửa end time thành 09:00 UTC trên Google; sync và GET task trả 09:00 UTC |
| Orbit cập nhật lần nữa | PUT deadline 09:30 UTC; Google hiển thị 09:15–09:30 UTC |
| Sync lặp | Hai lần sync sau cập nhật; Google tìm đúng một event QA |
| Mất quyền / refresh token hết hạn | Bốn regression cô lập 400 invalid_grant/401/403/404 đạt: requiresReconnect, ngừng retry, consent mới khôi phục sync. Chưa thu hồi quyền thật của client đang dùng |

Chỉ sửa việc/event **Orbit Render QA 2026-12-14**, không đụng lịch cá nhân.
Múi giờ Calendar đang là UTC và được giữ nguyên. 09:30 UTC = 16:30 Việt Nam.
Đồng bộ dùng polling/Đồng bộ ngay, không gọi là push hoặc đồng bộ tức thời.
OAuth state/ticket/account ownership vẫn giữ; không gộp account chỉ bằng email.

## APK, callback và kiểm tra tự động

- Thêm scheme `orbitadhd` và link callback cố định `orbitadhd://google-return`.
  Link không chứa code, state hoặc token. Giữ no-store, no-referrer và CSP.
- Đã inspect archive EAS: 73 files, không backend, secret, SQLite hoặc dump.
- Đã kiểm tra artifact thực: manifest/package/version, URL Render trong JS bundle,
  chữ ký APK v2 hợp lệ; certificate giữ nguyên so với APK 1.0.0.
- Cài vào **AVD riêng Orbit_Release_QA**, không gỡ/ghi đè app người dùng.
  Android resolve scheme tới `com.orbit.adhd/.MainActivity`.
- Chưa thao tác toàn bộ vòng OAuth browser → APK qua UI. Kiểm tra manifest và
  package resolution không thay cho nghiệm thu lifecycle/quay lại app.
- Backend 116 tests pass; mobile 63 tests pass; TypeScript pass;
  lint 0 errors, 35 warnings có sẵn. CI source xanh gồm container/PostgreSQL.
- Bổ sung bốn ca mất quyền Calendar; chạy lại AccountIsolationTest: 13 tests pass.
  Chỉ thay test/tài liệu/script sau source APK, không đổi runtime nên không build lại APK.

## Video và nghiệm thu còn lại

**Chưa có video.** Công cụ computer-use không nhận diện cửa sổ AVD riêng;
chọn native app emulator trả `Invalid app`. Không quay Expo Go để thay APK.
Có [script quay thủ công](../scripts/record-orbit-demo.sh) và
[kịch bản 3–5 phút](orbit-demo-recording-2026-12-14.md).

**Điện thoại thật: CHƯA NGHIỆM THU**, chủ dự án tự làm theo R-01–R-12 trong
[release handoff](release-handoff.md), đặc biệt Google quay lại app, tiếng Việt,
âm thanh, offline → đóng app → mở lại → sync và đổi tài khoản.

Render Free vẫn ngủ khi không hoạt động; đã quan sát trang APPLICATION LOADING
khi thức lại. Độ trễ này không được chữa bằng tăng timeout Gemini.
Email vẫn `MAIL_MODE=disabled`; reset/xóa tài khoản qua email trả chưa khả dụng.
Không đổi Neon/Flyway/dữ liệu hiện có. Không gọi bản này là stable/production-ready.

## Git và prerelease đã hoàn thành

- Dev đã kiểm chứng: `6a631d6f8b65fadda6076b4a6eee629f52d63de5`;
  [CI dev xanh](https://github.com/imkhari/Orbit/actions/runs/49213230791).
- [PR #12](https://github.com/imkhari/Orbit/pull/12) đã merge 25 commits dev vào main;
  merge SHA `70f0c7c4e2b4fd1dbbf14ba8b3d1229ad95b4031`.
  [CI bản ghép PR](https://github.com/imkhari/Orbit/actions/runs/49213416568) và
  [CI main sau merge](https://github.com/imkhari/Orbit/actions/runs/49214141112) đều xanh.
- Tag `v1.0.1-beta.1` trỏ đúng source APK **6ecfeb8**, không trỏ nhầm commit tài liệu.
  Các runtime files mobile/backend không đổi giữa source APK và bản merge main.
- [GitHub prerelease](https://github.com/imkhari/Orbit/releases/tag/v1.0.1-beta.1)
  đã publish ngày 14/12/2026 lúc **11:48:42 Việt Nam**; `prerelease=true`, không stable/latest.
- Hai assets APK và `.sha256` đã upload; GitHub digest khớp SHA-256 local.
  Không có asset video vì chưa quay được. Sau merge chỉ bổ sung link/bằng chứng tài liệu.
