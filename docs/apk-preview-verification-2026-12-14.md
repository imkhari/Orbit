# Orbit APK preview — kiểm chứng ngày 14/12/2026

**Bản mới nhất: APK 1.0.1** với scheme `orbitadhd`, source `6ecfeb8`, build
`2eb484a0-33df-4454-8796-cd4ce8656fea`. [Link tải, hash và bằng chứng mới](provider-release-verification-2026-12-14.md).

## Lịch sử APK 1.0.0 — được thay thế bởi 1.0.1

Đã cấu hình EAS `preview` trỏ backend Render và build APK thành công. Đây là
bản demo để cài thử; chưa nghiệm thu trên điện thoại thật hoặc phát hành stable.

| Thuộc tính | Kết quả |
| --- | --- |
| Project | `@imkharis-team/orbit-adhd` |
| Build ID | `facd1319-0683-49bc-94a8-c4a8ba5b9e81` |
| Build status | `FINISHED`, hoàn tất 13/12/2026 lúc 22:58:34 giờ Việt Nam |
| Source commit | `1d96809ec371581afb0169b8664ec8607706ce7c` trên dev |
| Profile | preview / internal / APK; Node 22.23.3 |
| App | Orbit 1.0.0, versionCode 1, package `com.orbit.adhd` |
| API đã đóng gói | `https://orbit-api-qxaz.onrender.com/api/v1` |
| Kích thước | 92.252.629 bytes, khoảng 87,98 MiB |
| Android | minSdk 24, targetSdk 36; arm64-v8a, armeabi-v7a, x86, x86_64 |
| Chữ ký | `apksigner verify --verbose --print-certs`: Verifies, v2=true, 1 signer |

- [Trang EAS build và cài đặt](https://expo.dev/accounts/imkharis-team/projects/orbit-adhd/builds/facd1319-0683-49bc-94a8-c4a8ba5b9e81)
- [Tải APK](https://expo.dev/artifacts/eas/IeUnqltQQM164tA7Vk7F3Lqi5OcpV2o3dpo1iK2b2us.apk)
- File local: `dist/release/Orbit-1.0.0-preview-1d96809.apk` (Git ignore).
- EAS metadata hiện ghi artifact hết hạn **27/12/2026 lúc 22:39:20 giờ Việt Nam**;
  lưu bản local khi bàn giao, không coi link EAS là nơi lưu release vĩnh viễn.

SHA-256 APK:

```text
3e2a611b7013c93002d75d882de658e27d2493568f2da0d6fc78333d24d617d7
```

SHA-256 certificate signer:

```text
412c2be7bc540e9315bb52c6722f3b130d8c78e0bf80133979d36414e730be00
```

## Đã kiểm tra

- EAS env project `preview` có `EXPO_PUBLIC_API_URL` đúng URL Render, visibility
  plaintext vì địa chỉ backend là thông tin công khai. Không đặt key/JWT trong app.
- Profile preview có `environment=preview`, `distribution=internal`, buildType APK.
  `app.config.js` kiểm tra URL HTTPS; local development không bị đổi sang cloud.
- `.easignore` giữ quy tắc loại file riêng của `.gitignore`, giới hạn archive chỉ
  mobile và root metadata cần build. Inspect thực tế có 73 files, không backend,
  SQLite, database dump, node_modules, env hoặc secret. Upload khoảng 230 KB.
- TypeScript pass, 63 mobile tests pass. [CI source commit xanh](https://github.com/imkhari/Orbit/actions/runs/49128969488).
- EAS tạo Android keystore đầu tiên của project; private keystore không lưu trong repo.
- Tải artifact bằng `eas build:download --build-id ...`; lượt tải HTTP client trực
  tiếp từng bị 403, còn EAS CLI tải thành công. Kiểm tra APK ZIP hợp lệ, manifest,
  package/version/ABI và chữ ký thực tế bằng Android SDK build-tools 37.0.0.
- Đọc `assets/index.android.bundle` bên trong APK và tìm thấy đúng URL Render.
  Đây là kiểm tra artifact thực tế, không chỉ suy luận từ env/config.
- Render HTTPS `/api/v1/health` trả UP trong lượt kiểm tra 14/12 sau cold start.
  Lượt đầu timeout; đây là giới hạn cần nghiệm thu tiếp ở trải nghiệm mở app.

## Cài thử trên Android

1. Mở link EAS build hoặc tải APK trên điện thoại; mở file vừa tải để cài.
2. Nếu Android yêu cầu cho phép cài ứng dụng từ trình duyệt/trình quản lý file,
   tự xem và quyết định cấp quyền cho nguồn tải bạn đang dùng.
3. Mở Orbit. APK tự dùng URL Render; không cần Metro, Expo Go hay backend local.
4. Nếu Render đang ngủ, mở health URL, chờ backend sẵn sàng rồi thử lại trong app.
5. Thử đăng ký/đăng nhập, nhập task tiếng Việt, nhiều việc, chia bước/focus,
   offline → mở lại → đồng bộ theo [phiếu nghiệm thu](release-handoff.md).

Nếu đã có bản debug `com.orbit.adhd` trên máy, Android có thể từ chối cập nhật vì
khác chữ ký. Không tự gỡ bản cũ khi còn outbox/dữ liệu chưa đồng bộ; đồng bộ và
sao lưu trước, hoặc cài APK trên thiết bị khác để nghiệm thu.

## Phạm vi chưa hoàn thành

APK chưa cài/chạy nghiệm thu trên máy thật trong phiên này; không khẳng định
đăng nhập, bàn phím, âm thanh, offline hay cold-start UX đã qua trên thiết bị.
Tại thời điểm build 1.0.0, Google/Gemini Render chưa cấu hình. Đến bản 1.0.1,
Gemini thật và Google/Calendar browser/API đã kiểm chứng theo báo cáo mới;
không suy ra vòng OAuth APK đã đạt từ bằng chứng này. Reset/xóa tài khoản qua email đang báo chưa khả dụng do
`MAIL_MODE=disabled`. Chưa quay video hoặc phát hành stable. Trạng thái Git/tag xem báo cáo mới.

Cấu hình APK trực tiếp được Expo hướng dẫn tại
[build APK](https://docs.expo.dev/build-reference/apk/); môi trường EAS tại
[environment variables](https://docs.expo.dev/eas/environment-variables/).
