# Kiểm chứng “Bước này vẫn khó” — 07/12/2026

Phạm vi/AC: [SR-01–SR-12](prd/04_STEP_REFINEMENT.md). Không khôi phục các thay đổi trợ năng đã hoàn tác; giữ UI và database hiện tại. Trạng thái commit/push xem lịch sử Git.

## Thay đổi

- Modal dùng chung tại Focus và Chi tiết việc, ba lý do, ngữ cảnh tùy chọn ≤1000 ký tự, Việt/Anh. Chỉ gọi AI khi nhấn gợi ý; xem/sửa trước duyệt.
- Preview không ghi checklist. Apply transaction chỉ thay bước mục tiêu, giữ các bước khác; expectedVersion và receipt chống ghi đè/replay trùng. Không thưởng XP/đổi task status.
- Dùng hạ tầng Gemini/PII/structured JSON sẵn có, model cấu hình và deadline tổng tối đa 5 giây kể cả retry. Provider lỗi/thiếu key có fallback phụ thuộc lý do và bước gốc.
- Command duyệt được persist trước gửi, tách account/API. `/check` chỉ đọc kết quả, không áp dụng command. Retry giữ nguyên key/payload; đọc task mới trước khi cập nhật cache. Response sau đóng/đổi account/remount bị bỏ qua.
- Mở hỗ trợ tạm dừng timer, không tự resume. Pomodoro giữ session key và thời gian còn lại; timer theo bước chỉ reset khi người dùng duyệt sau thông báo. Xóa account cũng xóa command refinement của owner.

## Kiểm tra tự động

| Kiểm tra | Kết quả |
| --- | --- |
| Backend toàn bộ | 99 tests, 0 failures/errors/skipped |
| Mobile toàn bộ | 43 tests, 0 failures |
| TypeScript | Đạt |
| ESLint | 0 errors, 35 warnings có trước |
| Expo Android export | Đạt; không phải build APK |
| Diff whitespace | Đạt |

Backend: ownership task/subtask, preview/check read-only, giữ ID/completedAt/tiến độ bước khác, thứ tự, version conflict, completed/deleted target, validation, idempotency sau mất ACK và sau edit mới, không cộng XP; provider redaction và timeout/invalid output.

Mobile: persist thất bại không gửi, mất ACK và reopen retry payload cũ, đối soát không apply lại, chủ account khác không thấy command, cleanup owner, late response sau đóng/đổi account/remount, validation và hành vi pause/advance của timer thật trong store.

## Android emulator — tài khoản QA riêng

[JSON kết quả không chứa token/account/task ID](test-evidence/step-refinement-2026-12-07/native-result.json).

- Mở từ Focus khi timer chạy → tạm dừng; hủy giữ checklist và version.
- Chọn lý do → nhấn gợi ý → nhận Gemini thật ở lượt thử này. Không suy ra độ ổn định/SLA từ một mẫu.
- Sửa tên gợi ý trong TextInput, cuộn tới CTA, duyệt và lưu đúng nội dung.
- Checklist 3 → 5 bước; syncVersion 2 → 3; giữ các bước ngoài mục tiêu và completedAt của bước đã xong. XP vẫn 0, task vẫn DOING.
- Focus chọn bước thay thế đầu tiên; Pomodoro vẫn hiển thị Paused, 24:52.
- Mở cùng modal từ Bảng → Chi tiết việc; đổi sang tiếng Việt vẫn có form hoạt động.
- Chuyển sang timer theo bước 4 phút, mở trợ giúp: có thông báo reset trước duyệt; hủy vẫn Paused/“Tiếp tục đếm giờ”. Nhánh reset khi duyệt có unit test store, không gán thành đã thử apply lần hai trên native.

| Form ban đầu | Preview đã sửa |
| --- | --- |
| ![Form EN](test-evidence/step-refinement-2026-12-07/form-en.png) | ![Preview EN](test-evidence/step-refinement-2026-12-07/preview-en.png) |

| Focus sau áp dụng | Điểm mở Chi tiết và tiếng Việt |
| --- | --- |
| ![Focus](test-evidence/step-refinement-2026-12-07/focus-after-apply-en.png) | ![Tiếng Việt](test-evidence/step-refinement-2026-12-07/details-entry-vi.png) |

## Giới hạn nghiệm thu

- Chưa thử APK/điện thoại thật hoặc hai thiết bị UI đồng thời; conflict và mất ACK có test tự động, không gán thành đã thử native toàn bộ.
- Gemini có thể timeout/quota và dùng fallback; đúng schema/thời lượng không chứng minh toàn bộ ngữ nghĩa. Người dùng cần duyệt các bước còn bao phủ mục tiêu, kể cả sau tự sửa tên.
- Chưa benchmark quota/rate limit mới; đây là feature online có durable retry theo người dùng, không thêm một offline mutation kind.
- Máy ảo ban đầu dùng bộ gõ tiếng Việt cho phím vật lý, khiến email QA bị đổi dấu khi inject. Đổi bàn phím và đối chiếu email trước khi login; không sửa TextInput ngoài phạm vi để né hiện tượng đó.
- Giữ một task QA để xem thử; dữ liệu công việc cá nhân không bị sửa/xóa.
