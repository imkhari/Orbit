# Quay demo APK Orbit — thủ công, 14/12/2026

Chưa có video trong lần bàn giao này: computer-use không nhận diện cửa sổ
Android Emulator riêng. Script dưới đây dành cho chủ dự án tự chạy và tự thao tác;
không dựng video thay cho nghiệm thu. Dùng APK **1.0.1 / source 6ecfeb8**, không Expo Go.

## Chuẩn bị

1. Cài APK preview vào máy ảo riêng đã đồng bộ/sao lưu; không gỡ app còn dữ liệu.
2. Mở health Render trước, đợi UP; đăng nhập bằng tài khoản demo không có thông tin riêng.
3. Tắt thông báo cá nhân; không quay nhập mật khẩu, consent có Gmail, token, Google Cloud
   hoặc trang Environment. Dùng việc “Ôn 10 từ vựng tiếng Hàn” và “Dọn bàn học”.
4. Tìm serial bằng `adb devices`; script chỉ chấp nhận serial dạng `emulator-*`.
   Máy ảo QA trong phiên làm việc là `Orbit_Release_QA`, lúc tạo có serial `emulator-5556`;
   kiểm tra lại, không mặc định serial luôn giữ nguyên.

Chạy từ thư mục repo, tự thao tác trong 180 giây khi script đang ghi:

```bash
bash scripts/record-orbit-demo.sh emulator-5556 /tmp/orbit-demo-1.0.1.mp4
```

Script dùng Android SDK adb, không ghi âm, không xóa file trên máy ảo và không ghi
đè output có sẵn. Xem hết MP4 bằng trình phát trước khi upload. Nếu cần lời thuyết
minh, thu bằng công cụ quay màn hình của hệ điều hành và giữ thời lượng 3–5 phút.

## Kịch bản ba phút

| Mốc | Thao tác và bằng chứng cần thấy |
| --- | --- |
| 00:00–00:15 | Tiêu đề “APK 1.0.1 trên Android Emulator — Render/Neon”; mở Hôm nay |
| 00:15–00:45 | Ghi hai việc có dấu, cuộn/tìm lại; không ghi đè việc đầu |
| 00:45–01:25 | Chia bước một việc; chờ response, chỉ gọi Gemini thật nếu response thực là `isFallback=false`; xem trước, sửa/bỏ chọn, xác nhận |
| 01:25–02:10 | Bắt đầu bước đầu, pause/resume, hoàn thành một bước; xem tiến bộ tuần |
| 02:10–02:40 | Ghi điểm dừng, rời và quay lại đúng nội dung |
| 02:40–03:00 | Nêu giới hạn: chưa thử máy thật, Render Free, Google Testing, email tắt; trỏ link repo/APK |

Nếu có 4–5 phút, thêm cảnh offline → sửa/tick → mở lại → sync, hoặc Calendar
hai chiều với event QA. Chỉ ghi “thành công” khi chính cảnh quay đã thể hiện.
Không hiển thị lịch/sự kiện cá nhân. Nếu dùng fallback thì ghi rõ fallback.

Sau khi xem và bảo đảm không lộ dữ liệu, upload video lên kênh bàn giao/release rồi
thêm link thật vào README. Không commit video lớn mặc định, không thêm URL giả.
