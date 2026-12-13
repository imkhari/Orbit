# Prompt triển khai chốt bản nộp Orbit

## Mục tiêu

Hoàn thiện bằng chứng, khả năng chạy lại và bản phân phối của Orbit theo PRD/AC
hiện hành. Giữ nền xanh đen và luồng ghi việc → chia bước → tập trung → hoàn thành.
Không thêm chức năng, không triển khai các Must Have đã chuyển vào archive.

## Ràng buộc

- Đọc AGENTS.md, PRD/AC hiện tại, README, beta-readiness và các báo cáo mới nhất.
- Không đưa application-secret.yml, .env, SQLite, token hoặc keystore vào Git.
- Không reset dữ liệu, sửa task cá nhân hoặc đưa các file xóa có trước vào commit.
- Giữ SQLite local, PostgreSQL production; không tự chuyển database nhà cung cấp.
- Phân biệt kết quả mock/API/native/emulator/điện thoại thật; chưa chạy ghi chưa chạy.
- Chỉ sửa đúng lỗi tái hiện được. Không force nâng major dependency hoặc hạ Expo.
- Không dùng địa chỉ HTTPS giả để vượt guard build APK.

## 1. Kiểm tra GitHub và CI

1. Ghi SHA đầy đủ của dev, đối chiếu với origin/dev và working tree.
2. Kiểm tra GitHub Actions của đúng SHA, lưu URL run, kết luận và thời điểm kiểm tra.
3. Nếu fail, đọc job/log, sửa nguyên nhân rồi chạy lại; không gọi test local là CI xanh.
4. Dùng run đang có, không tạo commit rỗng để ép workflow.

## 2. Đồng bộ tài liệu

1. Tạo báo cáo tổng hợp mới nhất, liên kết code/test và báo cáo bằng chứng.
2. Sửa thông tin cũ về board concurrency, Gemini 5 giây, Google thật và bulk save.
3. Bổ sung ba chức năng hiện có vào README: bước vẫn khó, tiến bộ tuần, điểm dừng.
4. Giữ bằng chứng lịch sử, phân biệt giới hạn cũ với phạm vi hiện tại.

## 3. Chạy từ clone sạch

1. Clone dev từ GitHub vào thư mục tạm, không copy secret/database/.env.
2. Dùng Node theo .nvmrc và JDK hỗ trợ; npm ci và Maven verify.
3. Chạy mobile tests/typecheck/lint và export Android. Ghi rõ export không phải APK.
4. Chạy script backend local bằng SQLite mới và cổng riêng.
5. Smoke test health, register/login, task tiếng Việt và AI fallback không key.
6. Kiểm tra bước đầu <5 phút, mọi bước ≤20 phút, Google thiếu cấu hình không chặn task.
7. Dừng riêng process test khi xong; không dừng backend cá nhân đang dùng.
8. Rà npm audit; thử bản vá tương thích ở clone trước, xác minh lại trước khi áp dụng.

## 4. Backend HTTPS và APK

1. Cần tài khoản triển khai, PostgreSQL riêng, domain/HTTPS và Expo/EAS account.
2. Build JAR; triển khai production với env theo backend/.env.production.example.
3. Không import secret local vào production; giữ ổn định JWT và khóa mã hóa Calendar.
4. Kiểm tra health, Flyway/validate, auth, fallback và email thật nếu bật flow email.
5. Đăng ký callback HTTPS trong Google Cloud và backend. Kiểm tra OAuth lại.
6. Cấu hình EAS project và EXPO_PUBLIC_API_URL HTTPS kết thúc /api/v1.
7. Build preview APK có ký; ghi SHA nguồn, URL tải và SHA-256 artifact.
8. Không coi có EAS profile hoặc JAR là đã deploy/build APK thành công.

## 5. Nghiệm thu và demo

1. Dùng tài khoản QA trên điện thoại thật. Theo checklist release-handoff.md.
2. Thử offline/force-close/reconnect, conflict/đổi account và tiếng Việt.
3. Thử Google hai chiều và soundscape trên APK, không chỉ Expo Go.
4. Quay video 3–5 phút theo kịch bản; chỉ dùng dữ liệu QA, không lộ email/key/token.
5. Đính kèm APK/video thật trong README/Release; không đặt link placeholder như đã có.

## 6. Chốt bản nộp

1. Chỉ chốt khi các gate đạt hoặc giới hạn được chủ dự án chấp nhận rõ ràng.
2. Commit/push đúng phạm vi lên dev và kiểm tra CI của SHA mới.
3. Merge dev → main sau kiểm chứng; tạo tag/release cùng SHA APK đã kiểm tra.
4. Release notes ghi thay đổi, bước chạy, artifact/checksum và giới hạn.
5. Không merge/tag stable khi còn thiếu endpoint, APK hoặc nghiệm thu máy thật.

## Tiêu chí hoàn thành

CI đúng commit xanh; bản sạch chạy được không secret; bảng AC có bằng chứng;
APK có ký gọi backend HTTPS thật; checklist thiết bị thật có kết quả; có video
và link tải; main/tag/release trỏ đúng bản đã thử. Thiếu tài khoản/URL/quyền thì
hoàn tất phần độc lập, ghi blocker cụ thể và chỉ yêu cầu thông tin còn thiếu.
