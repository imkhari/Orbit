# Kiểm chứng đợt hoàn thiện beta — 02/12/2026

Phạm vi gồm tài khoản, cấu hình môi trường, schema/backup và hàng đợi phiên tập trung. Không chuyển database sang Neon, không commit/push/deploy. Các thay đổi có sẵn của người dùng được giữ lại.

## Kết quả thực hiện

| Hạng mục | Bằng chứng |
| --- | --- |
| Refresh token hash, rotation, chống dùng lại/đồng thời | Integration test qua HTTP với SQLite và PostgreSQL, hai request refresh có đúng một request thành công |
| Logout và thu hồi access token | Session ID được đối chiếu trên mỗi request, test token cũ nhận 401 sau logout |
| Reset/đổi mật khẩu | Test mã hết hạn, dùng lại, 5 lần thử, cooldown, thu hồi nhiều thiết bị và giữ tài khoản khác |
| Google và email dùng chung phiên | GoogleIdentityService phát hành qua AuthSessionService, bộ kiểm thử OAuth mock và cách ly tài khoản vẫn chạy |
| Xóa tài khoản | Test xác nhận email, Google-only, dữ liệu task/subtask/focus/board/streak/Calendar/capture, thu hồi phiên và giữ tài khoản khác |
| Xóa dữ liệu local | Test lưu snapshot cache đã loại owner, giữ owner khác, chờ ghi bền vững, báo lỗi nếu storage không dọn được |
| Giới hạn yêu cầu | Test đổi header X-Forwarded-For không vượt limiter ở reset và change-password |
| Production | Test context từ chối thiếu JWT key trước datasource, chặn demo/email dev/schema update/CORS wildcard và kiểm tra khóa Calendar khi bật, không đăng ký logger mã local khi có profile production |
| Schema PostgreSQL | Flyway V1 chạy trên PostgreSQL tạm mới, Hibernate validate, test WIP=1 và idempotency đồng thời |
| Phiên offline | Test persist trước network, restart outbox, mất mạng/timeout/backoff, một lần gửi đồng thời, phân tách tài khoản, lỗi disk và lỗi vĩnh viễn |
| Timer hết khi app đóng | Test phục hồi từ timer lưu trong store khi mở Hôm nay, dùng đúng thời điểm kết thúc, không gửi dưới tài khoản khác |
| Mobile release config | Test từ chối API URL thiếu/HTTP và giữ Android package ID |

## Kiểm thử tự động

- Backend: **68 test, 0 failure, 0 error** trên bộ suite đầy đủ.
- PostgreSQL thật trong thư mục tạm: **19 integration test, 0 failure, 0 error**. Database mới được tạo riêng cho lượt chạy, không dùng dữ liệu project.
- Mobile: **16 test, 0 failure** qua `npm run test:release`.
- TypeScript: `tsc --noEmit` thành công.
- ESLint: **0 error, 35 warning**. Chẩn đoán React Compiler của UI Animated/effect hiện có là advisory, không tuyên bố đã sửa sạch toàn bộ warning.
- `git diff --check`: không có lỗi whitespace.
- Android Hermes bundle export thành công. Đây không phải APK/AAB có ký.

Test hàng đợi dùng storage/network có thể điều khiển để mô phỏng restart, timeout và lỗi disk. Đây là bằng chứng hành vi logic, không thay thế toàn bộ kiểm thử mất mạng/tắt tiến trình trên máy thật.

## Backup và restore đã thử

- SQLite gốc được mở chỉ đọc qua Online Backup API, snapshot có quyền file 0600, `PRAGMA integrity_check` trả `ok`.
- Tạo bản restore riêng từ snapshot, có 3 user và integrity `ok`.
- Backend mới khởi động thành công với bản SQLite restore trên cổng 8084, cập nhật schema local và cài index thành công. File demo gốc không bị thay thế.
- PostgreSQL `pg_dump -Fc` và `pg_restore` vào database rỗng riêng thành công. Flyway history giữ V1 success, bộ dữ liệu restore có 23 user và 2 focus session.
- Chưa cấu hình lịch backup cho môi trường triển khai tương lai.

## Kiểm tra Android UI theo adhd-ui-evaluator

Phạm vi là AccountSecurity, AuthScreen, phần tài khoản trong Settings và FocusSyncNotice, không chấm điểm lại toàn bộ app.

| Kiểm tra | Kết quả | Giới hạn |
| --- | --- | --- |
| Contrast | Pass cho màu chữ và input mới | Được tính từ token thực tế, không suy đoán từ ảnh |
| Touch target | Pass ở control mới | Input tối thiểu 48dp, ActionButton/ScreenHeader dùng control chung tối thiểu 44dp, gap 8dp trở lên |
| Haptic | Giữ Success ngay trong handler kết thúc, chống lặp khi retry | Chưa đo latency/rung trên thiết bị vật lý |
| UI states | Có validation, busy, success và lỗi, trạng thái chờ sync không chặn thao tác | Các ca network/disk được kiểm thử tự động |

| Cặp màu | Contrast |
| --- | --- |
| `#F8FAFC` trên `#0F172A` | 17.06:1 |
| `#F8FAFC` trên `#1E293B` | 13.98:1 |
| Border input `#64748B` trên `#1E293B` | 3.07:1 |
| `#38BDF8` trên `#0F172A` | 8.33:1 |

Đã mở app trong Expo Go trên Android emulator Medium_Phone, thử màn đăng nhập, reset và đổi mật khẩu. Xác nhận nhập Telex `tooi` thành `tôi`, chuyển Việt/Anh trong modal, cuộn Settings tới các thao tác tài khoản và các ô mật khẩu/nút xác nhận vẫn thấy khi Gboard mở. Thử đổi mật khẩu với tài khoản giả trong SQLite tạm, backend từ chối mật khẩu cũ và chấp nhận mật khẩu mới.

Không dùng panic red trong component mới. AI shimmer và luồng chia bước nằm ngoài phạm vi sửa. WIP được xác nhận bằng test backend đồng thời. Không đo trải nghiệm toàn bộ app trên máy thật hoặc xác nhận mọi cỡ chữ/hướng bàn phím bằng các lần thử này.

## Những bước cần môi trường thật

1. Cấu hình Resend với domain gửi đã xác minh và thử nhận email thật. Adapter hiện đã có, test tự động mock gửi email, UI smoke dùng chế độ local không gửi email ra ngoài.
2. Cung cấp URL backend HTTPS và EAS project/account để build APK preview có ký. Chưa có bản APK/AAB release trong đợt này.
3. Với PostgreSQL đã có dữ liệu, khảo sát schema/backup trước khi lập migration nâng cấp, không baseline tự động. PostgreSQL được xác minh ở đây là database test mới.
4. Thử thiết bị Android thật, đặc biệt force-close lúc timer hết, offline lâu ngày, cỡ chữ lớn và thông báo email thật.
5. Google OAuth/Calendar thật và deploy nằm ngoài đợt này.

Hướng dẫn cấu hình, lệnh chạy và vận hành ở [beta-readiness.md](beta-readiness.md).
