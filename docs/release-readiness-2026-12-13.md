# Orbit — chuẩn bị bản nộp ngày 13/12/2026

## Kết luận hiện tại

Bản `dev` nền `b5e6f27a1d6ff8444f84764191d21e9e3827245f` chạy được từ clone
sạch, không cần secret/database của máy phát triển. Đây là kiểm chứng kỹ thuật
cho bản nộp, **chưa phải release APK độc lập hoặc nghiệm thu điện thoại thật**.

[Prompt chi tiết](release-preparation-prompt.md) ·
[Các bước HTTPS/APK/demo còn lại](release-handoff.md) ·
[Kết quả dạng JSON](test-evidence/release-preparation-2026-12-13/result.json).

## Những bước đã thực hiện

| Hạng mục | Bằng chứng và giới hạn |
| --- | --- |
| CI của đúng commit | [Orbit CI 49113421549](https://github.com/imkhari/Orbit/actions/runs/49113421549) completed/success, head SHA b5e6f27…; không suy ra commit mới cũng xanh |
| Clone sạch | Clone dev từ GitHub vào thư mục tạm; xác nhận không có application-secret.yml, mobile/.env hoặc orbit-local.sqlite |
| Backend | Maven verify thành công trên Java 21, target Java 17; 113 tests, 0 failures/errors/skipped; tạo bootable JAR. CI dùng Java 17 |
| Mobile baseline | npm ci thành công trên Node 22.23.3; 63 tests pass; TypeScript pass; ESLint 0 errors/35 warnings; Android export pass |
| Runtime theo README | Script local cổng 8091, SQLite mới; health UP; register/login thành công; task tiếng Việt được giữ nguyên |
| Không có key/provider | AI trả fallback, 3 bước, bước đầu <5 phút, mọi bước ≤20; Google báo unavailable khi thiếu cấu hình và không chặn task |
| Google thật | [Báo cáo 13/12](google-calendar-verification-2026-12-13.md): API + Calendar UI hai chiều/ba sync không trùng; Android login/connect do chủ dự án xác nhận |
| Tài liệu | README bổ sung ba chức năng đã có; bảng đối chiếu cập nhật board concurrency, Gemini 5 giây và Google thật; giữ giới hạn native/thiết bị thật |

Không copy secret vào clone; không đụng SQLite cá nhân. Backend kiểm tra cổng
8091 được dừng sau đợt thử; backend cá nhân cổng 8080 được giữ nguyên.

## Dependency audit và bản vá

Trong baseline, npm audit báo 12 cảnh báo: critical1/high6/moderate4/low1.
Bản vá chỉ cập nhật sáu entry lockfile tương thích: cross-spawn 7.1.2,
follow-redirects 1.16.3, ws 7.5.15 và 8.23.2, node-forge 1.4.4, terser 5.51.4.

Mã mobile không import ba package @react-navigation/native, bottom-tabs,
native-stack; App.tsx dùng state để chuyển màn. Loại ba dependency chưa được dùng
đã bỏ chuỗi query-string/decode-uri-component có advisory high, không thay luồng
điều hướng hoặc nâng React Navigation lên major mới.

Sau vá còn **0 critical, 0 high, 3 moderate** thuộc một chuỗi
Expo → @expo/fingerprint → minimatch. Đây là dependency tooling/fingerprint;
không kết luận không có rủi ro chỉ vì chưa thấy khai thác. npm đề xuất force
hạ Expo để xử lý; không áp dụng. Nâng minimatch ngoài range upstream cần kiểm tra
tương thích riêng, không override ESM vào dependency CommonJS để làm đẹp số audit.
Theo dõi upstream và đánh giá lại trước khi phát hành rộng rãi.

Nguồn advisory: [decode-uri DoS](https://github.com/advisories/GHSA-qr28-fpjm-wq7f),
[cross-spawn Windows injection](https://github.com/advisories/GHSA-w3gc-668g-rf8f).
Audit phản ánh registry ở thời điểm chạy, không thay thế rà soát bảo mật đầy đủ.

Sau khi cài lại bằng npm ci từ lockfile đã vá: **63/63 tests pass**, TypeScript
pass, lint 0 errors/35 warnings và export Android pass. Các kết quả này chạy lại
trên clone tạm sau thay đổi dependency, không lấy test baseline để suy ra.

## Đối chiếu các gate chất lượng hiện hành

| Gate | Bằng chứng hiện có | Phần còn lại |
| --- | --- | --- |
| Q-01 ownership/auth/error masking | Integration auth/account isolation/task mutation, CI và verify trên clone sạch | Rà vận hành HTTPS/email thật khi deploy |
| Q-02 account/outbox/conflict | Mobile tests và báo cáo offline trước đây | Hai UI thật đồng thời, APK và đổi account khi pending |
| Q-03 offline/restart/ACK/storage/conflict | Task/focus outbox tests và [bằng chứng offline](priorities-verification-2026-12-05.md) | Force-close/mất mạng trên điện thoại thật |
| Q-04 Việt/Anh và tiếng Việt | Smoke API giữ nguyên task có dấu; locale/settings và báo cáo Telex trước đây | Thử đổi ngôn ngữ, mở lại và nhập dấu trên APK thật |
| Q-05 giao diện/trợ năng | Type/lint; ảnh bàn phím và luồng native trong các báo cáo | Font lớn/screen reader và bàn phím thiết bị thật |
| Q-06 PII và bảo mật provider | AI/PII integration; audit dependency và secret không có trong clone; [hardening](offline-privacy-hardening-2026-12-04.md) | Không bảo đảm Zero-PII; cần review vận hành provider thật |
| Q-07 clone/run/provider/benchmark | Clone sạch runtime và [Google thật](google-calendar-verification-2026-12-13.md), [Gemini 5s](gemini-5s-verification-2026-12-05.md) | Không suy ra p95 hoặc quota dài hạn; deploy/APK còn chờ |

Xem định nghĩa chính xác tại [AC hiện hành](prd/03_USER_STORIES_AC.md).
Đây là bảng bằng chứng, không chấm điểm môn học hoặc xác nhận toàn bộ AC đã pass.

## Blocker tại thời điểm báo cáo 13/12

> Cập nhật hiện tại nằm ở [provider/APK 14/12](provider-release-verification-2026-12-14.md).
> Các mục Google/Gemini chưa cấu hình và APK 1.0.0 bên dưới là lịch sử, không phải trạng thái mới nhất.

1. **Backend Render đã Live** tại https://orbit-api-qxaz.onrender.com/api/v1,
   commit `fc7cada`, CI xanh; health HTTPS 200, root 404, API riêng tư 401. Chủ dự
   án đã cho phép chuyển bộ secret DB/JWT cần thiết. [Flyway Neon](flyway-legacy-adoption.md)
   qua nhánh riêng, backup/restore và baseline V3 nhánh gốc; dữ liệu 11 bảng giữ
   nguyên. Demo không email (`MAIL_MODE=disabled`), reset/delete trả 503 rõ ràng.
   Google/Calendar và Gemini production chưa cấu hình; chưa nghiệm thu provider
   thật trên Render. Xem [bằng chứng triển khai](render-deployment-verification-2026-12-13.md).
2. Cập nhật 14/12: EAS preview đã trỏ Render; APK 1.0.0 build
   `facd1319-0683-49bc-94a8-c4a8ba5b9e81` FINISHED, chữ ký và URL trong bundle đã
   kiểm chứng. [Link/file/hash APK](apk-preview-verification-2026-12-14.md).
3. Chưa có phiếu nghiệm thu APK/điện thoại thật và video demo mới.

Kiểm tra sau deploy/sửa root 404: backend 116 tests, mobile 63 tests, TypeScript
pass; lint 0 errors/35 warnings. Regression adoption trên PostgreSQL 18 local
đã qua rollback, nhầm đích, thiếu backup, schema drift, orphan và apply lặp lại.
Email thật vẫn chưa nghiệm thu; không gọi bản demo này là release đầy đủ.

Do đó **chưa merge main, tạo tag hay publish release stable**. Không tạo link tải
video khi chưa có artifact. APK preview đã có, vẫn cần hoàn thành release-handoff rồi
kiểm tra CI/SHA/hash APK trước khi chốt bản nộp.
