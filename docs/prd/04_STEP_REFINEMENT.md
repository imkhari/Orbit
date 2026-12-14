# Bước này vẫn khó — yêu cầu và AC

Phạm vi chủ dự án phê duyệt ngày 07/12/2026, bổ sung PRD/AC 3.0.1.
Không coi có code hoặc mock test là đã nghiệm thu trên máy thật.

| ID | Tiêu chí nghiệm thu |
| --- | --- |
| SR-01 | Focus và Chi tiết việc mở cùng modal cho bước đã lưu, chưa hoàn thành; không thêm route. |
| SR-02 | Ba lý do; ngữ cảnh tối đa 1000 ký tự; chỉ gọi AI khi nhấn gợi ý. |
| SR-03 | Duyệt/sửa 2–3 bước, bước đầu 1–4 phút, còn lại 1–20 phút; hủy không ghi checklist. |
| SR-04 | Lọc PII cả task/bước/ngữ cảnh, model cấu hình, deadline chung ≤5000ms kể cả retry; fallback có nhãn. |
| SR-05 | Transaction chỉ thay bước mục tiêu; giữ ID/completedAt/trạng thái bước khác, thứ tự nhất quán; không cộng XP/đổi task/WIP. |
| SR-06 | Kiểm tra ownership task/subtask và expectedVersion; từ chối bước hoàn thành/xóa/thay đổi, không ghi đè. |
| SR-07 | Retry cùng key/payload trả cùng kết quả; mất ACK không chèn trùng; không tái dùng key cho payload khác. |
| SR-08 | Đóng/đổi account bỏ qua response cũ; lưu command ổn định trước gửi để đối soát khi kết quả chưa rõ, kể cả mở lại app. |
| SR-09 | Mở từ Focus tạm dừng, không tự resume; áp dụng chọn bước mới đầu tiên. Pomodoro giữ timer; reset timer bước cần thông báo và duyệt. |
| SR-10 | Yêu cầu kết nối/task đã đồng bộ; giữ draft khi lỗi; không thay outbox offline cũ hoặc gửi command mới khi kết quả cũ chưa rõ. |
| SR-11 | Gợi ý giữ mục tiêu bước gốc, phụ thuộc lý do, không chỉ đổi tên/thời gian, không bịa công cụ; người dùng duyệt ngữ nghĩa. |
| SR-12 | Việt/Anh, dark UI cũ, không animation mới; regression capture/checklist/WIP/focus/offline vẫn đạt. |

Không xử lý bản nháp AI chưa duyệt, không khôi phục đợt trợ năng đã hoàn tác.
