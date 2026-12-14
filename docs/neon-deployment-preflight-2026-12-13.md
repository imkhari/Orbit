# Neon deployment preflight — 13/12/2026

> Phần khảo sát dưới đây ghi trạng thái **trước tiếp nhận**. Sau đó đã thử trên
> nhánh Neon riêng, backup/restore và baseline V3 lên nhánh gốc theo lựa chọn
> chủ dự án; dữ liệu giữ nguyên. Kết quả mới tại [Flyway adoption](flyway-legacy-adoption.md).
> Bản deploy được chọn là demo `MAIL_MODE=disabled`, chưa nghiệm thu email thật.

## Kiểm tra đã thực hiện

Dùng plugin Neon đã xác thực và kết nối PostgreSQL chỉ đọc với credential sẵn có;
không tạo database/branch mới, không sửa dữ liệu hoặc chạy migration.

- Khớp endpoint trong JDBC URL gốc với project `plain-block-68539404`, branch
  `br-polished-sky-azbdmrkw`, database `orbit_db`, vùng Singapore.
- Database active; MCP đọc được 11 bảng ứng dụng trong public, tổng 90 cột.
- Kết nối pooled từ máy local bị timeout; direct cùng endpoint/credential trả
  `SELECT 1` thành công với TLS verify-full và default_transaction_read_only.
- File `.env.production.local` riêng đã chuyển DB_URL sang direct đã kiểm tra;
  không thay username/password, không đưa credential vào repo.
- Có dữ liệu ứng dụng; không phải database mới/rỗng.
- Có `tasks.sync_version`, `tasks.resume_note`, bảng mutation receipts và index WIP.
- Không có `public.flyway_schema_history`.

## Khoảng cách với V1–V3

Đối chiếu catalog với SQL migration trong repo cho thấy schema kiểu Hibernate cũ:

- Chưa có năm index: `idx_boards_user`, `idx_tasks_user`, `idx_tasks_board`,
  `idx_subtasks_task`, `idx_focus_sessions_user_created`.
- Chưa có FK user_id → users cho `calendar_connections`, `refresh_tokens`,
  `password_reset_tokens`. Kiểm tra aggregate không thấy orphan ở ba bảng này
  tại thời điểm đọc; không bảo đảm dữ liệu không đổi sau đó.
- Một số constraint/index cùng chức năng có tên do Hibernate sinh; không được
  tạo lại chỉ vì khác tên. Schema còn có enum CHECK do Hibernate sinh.

Không coi các cột đã tồn tại là đủ để baseline Flyway V3. Không chạy V1 lên
database hiện tại; không bật baseline-on-migrate hoặc tắt Flyway để ép deploy.

## Trình tự tiếp theo

1. Chụp backup hoặc dùng branch cô lập của đúng database trước mọi thay đổi schema.
2. Chuẩn bị kế hoạch tiếp nhận schema cũ vào Flyway, thử trên bản cô lập; xác minh
   index/FK/default/nullable/UUID/timestamp và bảo toàn dữ liệu trước khi chọn
   baseline version. Không sửa migration V1–V3 đã được kiểm chứng cho database mới.
3. Chỉ áp dụng quy trình đã kiểm chứng lên đúng database đích; giữ production
   `ddl-auto=validate` và `baseline-on-migrate=false` trong cấu hình thường trực.
4. Bổ sung MAIL_API_KEY/MAIL_FROM thật: hiện file production riêng chưa có hai giá trị.
5. Triển khai Render và nghiệm thu health/auth/task/Google qua HTTPS sau khi đủ điều kiện.

## Giới hạn

Phiên điều khiển trình duyệt hiện không khả dụng, nên chưa xác nhận form Render
đã bỏ hết các giá trị provider cũ. Chưa deploy backend, không có health URL Render
đã kiểm chứng, chưa thử gửi email thật hoặc APK. Neon CLI/MCP đã kết nối không
đồng nghĩa database đã sẵn sàng bật Flyway production.

Chỉ lưu metadata schema và kết quả tổng hợp; không lưu mật khẩu, token, email
hoặc nội dung công việc từ database vào báo cáo.
