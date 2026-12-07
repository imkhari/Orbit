# Kiểm chứng bước nhỏ hoàn thành trong tuần — 07/12/2026

Phạm vi: [WS-01–WS-07](prd/05_WEEKLY_STEPS.md). Một chỉ số phụ tại Hôm nay,
không thêm thống kê focus, số việc, bảng xếp hạng hoặc lịch sử sự kiện vĩnh viễn.

## Cách tính và dữ liệu

`GET /api/v1/users/me/progress/weekly-steps` chỉ đếm subtask thuộc tài khoản
đăng nhập, hiện completed và completedAt trong tuần theo múi giờ thiết bị.
Tuần bắt đầu thứ Hai, cận cuối là thứ Hai kế tiếp và không được tính vào tuần cũ.
Bỏ tick/xóa step sẽ giảm số; bước chỉ lưu offline chưa được cộng vào số server.
Gồm toàn bộ board, không suy từ XP hoặc danh sách task đã tải trên mobile.
Không thêm migration, không đổi cơ chế XP, checklist hoặc outbox.

Snapshot tách account/API và chỉ hiện đúng tuần/timezone. Server response mới
thắng response cũ; logout/chuyển account không tiếp nhận response cũ. Khi cache
không ghi được, vẫn hiện số server kèm thông báo. Xóa account xóa snapshot tương ứng.

## Kết quả

| Kiểm tra | Kết quả |
| --- | --- |
| Backend toàn bộ | 105 tests, 0 failures/errors/skipped |
| Mobile toàn bộ | 52 tests, 0 failures |
| TypeScript | Đạt |
| ESLint | 0 errors, 35 warnings có trước |
| Expo Android export | Đạt, không phải APK |
| Android UI | Thẻ Việt/Anh hiển thị dưới hành động chính; mất backend vẫn có số liệu đã lưu và nhãn rõ, kết nối lại đã cập nhật; trả về tiếng Việt, không sửa/tick/xóa việc |

Backend tests gồm ranh giới tuần loại trừ cận cuối, Vietnam/UTC lệch ngày,
DST, giao năm, ownership, retry không đếm trùng, bỏ tick, xóa task và missing dates.
Mobile tests gồm timezone/calendar, zero hợp lệ, cache lỗi/hết tuần/sai account,
offline, response đến sai thứ tự, đóng/đổi account, storage failure và purge owner.

[Trạng thái kiểm chứng Android không chứa tên task/account ID](test-evidence/weekly-steps-2026-12-07/native-result.json).
Ảnh màn hình chỉ lưu tạm vì chứa công việc cá nhân; không đưa ảnh đó vào repo.

## Giới hạn

- Chưa thử APK/điện thoại thật; native UI không được dùng để thay thế toàn bộ test queue/conflict.
- Dữ liệu cũ không có completedAt không thể suy ngược tuần hoàn thành nên không tính.
- Đây là trạng thái các bước còn tồn tại và đang hoàn thành, không phải lịch sử mọi lần hoàn thành.
- Trạng thái commit/push xem lịch sử Git.
