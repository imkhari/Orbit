# Ghi điểm dừng để quay lại — 07/12/2026

Tính năng được chủ dự án yêu cầu. Một đoạn riêng theo task, không trùng ghi chú chung,
không có lịch sử note, nhắc việc hay AI. Các thay đổi tiến bộ tuần chưa commit vẫn giữ nguyên.

| ID | AC |
| --- | --- |
| RN-01 | Focus có nút phụ “Ghi điểm dừng”; nội dung tùy chọn “Lần tới bắt đầu từ…” tối đa 1000 ký tự. Không bắt nhập khi pause/thoát. |
| RN-02 | Lưu theo task; xem/sửa/xóa; Hủy không ghi. Mở lại Focus thấy note, Hôm nay có preview khi tiếp tục task, Chi tiết việc đọc được note. |
| RN-03 | Lưu/xóa qua UPDATE outbox hiện tại: persist trước network, có optimistic state, retry/idempotency và version conflict. Không có queue mới. |
| RN-04 | Draft mở từ note cũ không âm thầm đè note vừa đổi trong cache; báo giữ draft để xem lại. Phản hồi sau đổi account/đóng editor không tác động account mới. |
| RN-05 | Update khác không xóa note; JSON null/thiếu giữ nguyên, chuỗi rỗng/xuống dòng trắng xóa. Không đổi title/description/checklist/XP/status/WIP hoặc timer. |
| RN-06 | Task ownership bắt buộc; lọc độ dài API, retry cùng key không ghi trùng; xóa account/task dùng cơ chế dữ liệu hiện có. |
| RN-07 | Việt/Anh, dark tokens, touch targets ≥44, không animation mới; điểm dừng không được tự gửi Gemini hoặc Google Calendar. |
| RN-08 | PostgreSQL có migration V3; SQLite local cập nhật schema mà không reset file dữ liệu. Không chỉnh/xóa công việc cá nhân để test. |
