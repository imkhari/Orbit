# Kiểm chứng Google OAuth và Calendar thật — 13/12/2026

> Đây là báo cáo **local ngày 13/12**. Kết quả mới trên Render và giới hạn APK
> nằm ở [báo cáo 14/12](provider-release-verification-2026-12-14.md); không gộp hai môi trường.

## Môi trường và phạm vi

Backend local Spring Boot, profile SQLite, callback localhost; baseline `4e0cfe1`.
Có sửa hàng đợi âm thanh local, không đổi mã OAuth/Calendar trong đợt này.
Google OAuth và Calendar dùng dịch vụ thật, không mock provider.

Chủ dự án đã thử thành công đăng nhập Google, liên kết tài khoản và cấp quyền
Calendar trên Android Emulator. Agent kiểm tra bổ sung bằng phiên OAuth riêng,
API Orbit và giao diện Google Calendar trên trình duyệt. Không coi API là bằng
chứng thao tác tạo/sửa ngày hẹn qua giao diện Android.

## Kết quả

| Ca | Kết quả | Bằng chứng/phạm vi |
| --- | --- | --- |
| Cấu hình backend | Đạt | Health UP; OAuth start HTTP 200; client/callback đúng cấu hình; PKCE S256; khóa mã hóa 32 byte |
| Đăng nhập, liên kết và kết nối Calendar trên Android | Chủ dự án xác nhận đạt | Phản hồi trong phiên làm việc; không lưu ảnh chứa email |
| Đăng nhập lại Google qua trình duyệt | Đạt | Chọn tài khoản đã liên kết, hoàn tất callback, finish trả session; không xin thêm quyền Calendar |
| Orbit → Google | Đạt | Tạo việc QA qua API, đặt deadline `2026-12-14T08:00:00Z`; Google hiển thị đúng một sự kiện trong Orbit Tasks |
| Google → Orbit | Đạt | Sửa giờ kết thúc trên giao diện Google từ 08:00 thành 09:00 UTC; sync và GET task trả deadline `2026-12-14T09:00:00Z` |
| Sửa ngày hẹn trong Orbit | Đạt qua API | Đổi thành `2026-12-14T09:30:00Z`; Google hiển thị sự kiện 09:15–09:30 UTC, thời lượng 15 phút |
| Đồng bộ lặp | Đạt với ca thử | Gọi sync thêm ba lần; trong tuần đang xem vẫn chỉ có một sự kiện mang đúng tên QA, không phát sinh bản trùng |
| Mở lại Android | Chủ dự án xác nhận còn đăng nhập | Ảnh được cung cấp sau khi mở lại hiển thị Hôm nay và việc QA; không tự suy ra đã force-stop hoặc refresh token hết hạn |
| Kết nối và sync ngay sau mở lại Android | Chưa xác nhận trực tiếp | Cần kiểm tra trạng thái trong Cài đặt → Tài khoản và Đồng bộ ngay |
| APK độc lập/điện thoại thật | Chưa kiểm tra | Không suy ra từ Expo Go/máy ảo |

Google Calendar của tài khoản thử đang hiển thị **UTC**. Deadline cuối
09:30 UTC tương ứng **16:30 ngày 14/12/2026 ở Việt Nam**; đây là cùng một thời
điểm. Không đổi thiết lập múi giờ của tài khoản khi nghiệm thu.

[Kết quả đã loại thông tin cá nhân](test-evidence/google-calendar-2026-12-13/result.json).
Không lưu client secret, token, Google subject, email, calendar ID hoặc ảnh lịch
cá nhân vào repo. Phiên QA riêng đã được logout và file token tạm đã được xóa;
phiên đăng nhập trên Android không bị logout.

## Dữ liệu và giới hạn còn lại

Giữ việc **Orbit Calendar QA 2026-12-13** cùng sự kiện tương ứng để chủ dự án
đối chiếu trên app/lịch. Không sửa việc cá nhân có sẵn; không ngắt kết nối Google.

Chưa thử mất mạng/refresh token hết hạn/thu hồi quyền với provider thật, nhiều
thiết bị đồng thời hoặc khả năng chạy APK độc lập. Không có video demo mới được
quay trong đợt này. Cần backend HTTPS và cấu hình callback/API phù hợp khi phát
APK cho người khác dùng ngoài máy phát triển.
