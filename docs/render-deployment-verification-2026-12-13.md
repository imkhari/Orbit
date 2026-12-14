# Nghiệm thu backend Render — 13/12/2026

Backend demo đã **Live** lúc 22:29:59 giờ Việt Nam, sau khi thử Flyway trên nhánh
Neon riêng và áp dụng lên nhánh gốc theo lựa chọn chủ dự án. Chủ dự án đã cho
phép chuyển các biến cần thiết sang Environment Render; không upload toàn bộ
file `.env.production.local` hoặc đưa secret vào Git.

| Thành phần | Giá trị đã xác nhận |
| --- | --- |
| API base | https://orbit-api-qxaz.onrender.com/api/v1 |
| Health | https://orbit-api-qxaz.onrender.com/api/v1/health |
| Service | `orbit-api`, `srv-dcfbf66gekts73ahl3b0` |
| Deploy cuối | `dep-dcfbi9q9lscs738dfrig`, trạng thái Deploy succeeded / Live |
| Commit app | `fc7cadaeb3d5df29fc3563ea58300f93f8b46fdb`, nhánh dev |
| Gói / vùng | Free / Singapore; không tạo database Render hoặc nâng gói |
| Runtime | Docker, Java 17, profile production, cổng Render 10000 |
| Database | Neon gốc `orbit_db`, public, Flyway baseline V3; không có migration pending |
| Email | `MAIL_MODE=disabled`, lựa chọn demo rõ ràng của chủ dự án |
| CI | [49127632590 — success](https://github.com/imkhari/Orbit/actions/runs/49127632590) |

## Kiểm tra trên URL thật

Thực hiện lúc 22:30 giờ Việt Nam, bằng HTTP client kiểm tra TLS mặc định:

| Request | Kết quả |
| --- | --- |
| GET `/` | 404, ApiResponse an toàn, không có stack trace |
| GET `/api/v1/health` | 200, `status=UP` |
| GET `/api/v1/tasks` không token | 401 |
| GET `/api/v1/auth/me` không token | 401 |
| POST `/api/v1/auth/forgot-password` với email fixture | 503, `EMAIL_DELIVERY_UNAVAILABLE` |

Không đăng ký tài khoản, tạo task, đặt lại mật khẩu hoặc xóa dữ liệu thật để
smoke test. Fingerprint của 11 bảng ứng dụng Neon khớp trước/sau startup và lượt
smoke HTTPS đầu tiên. Production log xác nhận Flyway V3, schema up-to-date,
EntityManagerFactory khởi tạo thành công; không chạy Hibernate update.

Render gọi `/` khi kiểm tra dịch vụ đã phát hiện trường hợp NoResourceFoundException
bị mapper chung trả 500. Commit `fc7cada` thêm handler 404 và regression giữ health
200. Backend local **116 tests, 0 failures/errors**; CI cả ba job xanh, gồm container
production với PostgreSQL và regression Flyway adoption. Mobile vẫn 63 tests,
TypeScript pass, lint 0 errors/35 warnings theo commit trước; CI commit cuối xanh.

## Giới hạn của bản demo này

- Chưa bật Resend; quên mật khẩu/xóa tài khoản bằng mã email chưa khả dụng. Không
  log mã, không bỏ qua xác minh và không giả lập gửi email thành công. Release
  đầy đủ cần cấu hình dịch vụ email thật và nghiệm thu gửi/nhận.
- Google OAuth/Calendar chưa bật trên Render. Cần thêm Google env/key ổn định,
  callback HTTPS thực tế trong Google Cloud và nghiệm thu lại OAuth/Calendar.
  Kết quả Google local trước đây không chứng minh production đã hoạt động.
- Chưa chuyển Gemini key lên Render; dùng heuristic fallback. Thiếu key là lựa
  chọn được hỗ trợ, không phải bằng chứng Gemini production đã được nghiệm thu.
- Render Free có thể ngủ khi không hoạt động. Lần khởi động mới quan sát khoảng
  2 phút 15 giây; không suy ra cold-start SLA, độ trễ Gemini hoặc hiệu năng tải lớn.
- Flyway hiện vẫn cảnh báo PostgreSQL 18 mới hơn dải thư viện đã kiểm thử, dù
  baseline/validate thực tế và các regression PostgreSQL 18 đã qua. Xem
  [quy trình Flyway](flyway-legacy-adoption.md), không che cảnh báo.
- URL mobile/EAS chưa đổi, chưa có APK/video/nghiệm thu điện thoại thật. Chưa
  merge main, tạo tag hoặc gọi bản demo này là stable release đầy đủ.

## Bước tiếp theo

1. Bật Google/Gemini production nếu bản demo cần hai provider này; giữ secret ở
   Render, không đặt trong `EXPO_PUBLIC_*`.
2. Đặt `EXPO_PUBLIC_API_URL=https://orbit-api-qxaz.onrender.com/api/v1` trong môi
   trường EAS preview, build APK và nghiệm thu theo [bàn giao release](release-handoff.md).
3. Ghi APK hash/build ID và video thật; chỉ chốt phiên bản nộp sau các gate đó.
