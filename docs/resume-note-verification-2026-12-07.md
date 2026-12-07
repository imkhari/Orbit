# Kiểm chứng “Ghi điểm dừng để quay lại” — 07/12/2026

[Phạm vi/AC RN-01–RN-08](prd/06_RESUME_NOTE.md). Trạng thái commit/push xem lịch sử Git.
Các thay đổi tiến bộ tuần có trước được giữ nguyên.

## Hành vi

Focus có nút phụ ghi/sửa điểm dừng; text tùy chọn ≤1000 ký tự, lưu theo task,
khác description. Preview trong Focus, Hôm nay (hai dòng) và Chi tiết việc.
Editor có Lưu, Hủy, xác nhận Xóa; không buộc nhập khi pause/thoát.
Thao tác ghi note không gọi pause/resume/reset timer và không tự kết thúc phiên.

Lưu/xóa dùng UPDATE outbox đã có: persist trước network, overlay vào cache,
retry cùng key, conflict cần giải quyết rõ. Guard draft trước enqueue phát hiện
note trong cache vừa thay đổi; không tự đè. Account change/unmount bỏ phản hồi cũ.
Note null/thiếu giữ nguyên trên API, chuỗi rỗng/whitespace xóa; metadata khác giữ note.
Không đưa note vào input Gemini hoặc Google Calendar.

## Kiểm chứng

| Kiểm tra | Kết quả |
| --- | --- |
| Backend toàn bộ (SQLite) | 108 tests, 0 failures/errors/skipped |
| PostgreSQL 18 tạm | 35 integration tests, 0 failures/errors/skipped; Flyway V1/V2/V3 thành công, Hibernate validate |
| Mobile toàn bộ | 56 tests, 0 failures |
| TypeScript | Đạt |
| ESLint | 0 errors, 35 warnings có trước |
| Expo Android export | Đạt, chưa phải APK |
| SQLite runtime | Có cột resume_note sau restart, không reset file database |
| Android native | Mở Focus → Ghi điểm dừng; có ô nhập, Lưu/Hủy; Hủy trở về Focus |

Backend tests: CRUD/null/whitespace, owner isolation, giới hạn 1000/1001, giữ task
notes/status/checklist/XP, replay/stale version và receipt UPDATE cũ không có field mới.
AI request test đảm bảo marker note riêng tư không xuất hiện trong payload provider.
Mobile tests: note tiếng Việt và newline, draft stale, lưu/xóa offline qua restart,
lost ACK giữ key/version và lỗi disk phục hồi note cũ mà không gửi network.

[Native evidence tối thiểu](test-evidence/resume-note-2026-12-07/native-result.json).
Không đưa ảnh/tên việc cá nhân vào repo. Không lưu note thử lên task cá nhân;
luồng lưu/xóa đã kiểm qua API integration và mobile store, chưa gán thành native save pass.

PostgreSQL là cluster loopback tạm, đã dừng và xóa; app vẫn dùng SQLite.
Chưa nghiệm thu APK/điện thoại thật, native force-close/offline hay hai UI cùng sửa note.
Migration đã chạy trên database PostgreSQL test mới; không tuyên bố đã triển khai lên production.
