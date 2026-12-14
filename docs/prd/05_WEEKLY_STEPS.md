# Bước nhỏ đã hoàn thành trong tuần — 07/12/2026

Phạm vi được chủ dự án yêu cầu: một thẻ phụ trong Hôm nay; chỉ số bước nhỏ,
không triển khai số việc, thời gian focus, biểu đồ, so sánh hay bảng xếp hạng.

| ID | AC |
| --- | --- |
| WS-01 | Đếm các subtask hiện đang completed, có completedAt thuộc tuần hiện tại của tài khoản đăng nhập; gồm các board của tài khoản, không dùng client cache task/XP làm tổng. |
| WS-02 | Tuần từ thứ Hai 00:00 đến thứ Hai kế tiếp, cận cuối loại trừ, theo IANA timezone thiết bị; đúng cả DST và giao năm. Header sai trả 400, thiếu dùng UTC. |
| WS-03 | Tick/retry cùng bước không cộng trùng; bỏ tick giảm tổng; step đã xóa không tính. Đây là ảnh chụp trạng thái hiện tại, không phải lịch sử vĩnh viễn. |
| WS-04 | Thẻ bên dưới hành động chính, UI Việt/Anh, dark tokens, không animation/mục tiêu áp lực hoặc màu đỏ. Zero, loading, lỗi không bị diễn giải sai thành số 0. |
| WS-05 | Khi offline có thể xem snapshot server đã lưu đúng account/API/tuần/timezone; ghi rõ bản lưu và thay đổi pending. Không cộng phỏng đoán thao tác offline vào số liệu đã đồng bộ. |
| WS-06 | Tự refresh khi task/checklist/queue thay đổi, app trở lại foreground hoặc sang tuần; có retry. Bỏ response cũ, không lộ số account cũ khi chuyển tài khoản. |
| WS-07 | Xóa account xóa snapshot của owner đó; không động dữ liệu owner khác. Cache lưu thất bại không làm mất số liệu server đang hiển thị. |

Không thay cơ chế thưởng XP, hoàn thành checklist, WIP hoặc hàng đợi hiện tại.
