# Quyết định công nghệ và hiện trạng Orbit — 05/12/2026

## Quyết định và phạm vi

Chủ dự án xác nhận Spring AI, WatermelonDB, model Gemini cố định và webhook/WebSocket là lựa chọn thiết kế ban đầu, không phải công nghệ bắt buộc của đề tài. Giữ implementation hiện tại; không đổi code/dependency/database trong đợt cập nhật này. Đây là xác nhận của chủ dự án, không phải biên bản giảng viên nghiệm thu.

**Cập nhật quyết định phạm vi sau xác nhận tiếp theo của chủ dự án:** [PRD 3.0.0](../prd/02_PRD.md) và [AC 3.0.0](../prd/03_USER_STORIES_AC.md) nay là baseline hiện tại. [PRD 2.1](../prd/archive/02_PRD_v2.1.0.md) và [AC 2.0](../prd/archive/03_USER_STORIES_AC_v2.0.0.md) giữ làm lịch sử. Chọn energy thủ công, ba tab/nút, XP hiện tại và Google polling có điều kiện; các chức năng mở rộng để cân nhắc sau. Đây là điều chỉnh phạm vi được ghi rõ, không coi mọi AC cũ đã đạt. [Ma trận](../requirements-traceability-2026-12-04.md) giữ đối chiếu lịch sử; ownership, WIP và không mất dữ liệu vẫn là gate chất lượng.

## Công nghệ đang khai báo và sử dụng

Phiên bản dưới đây lấy từ manifest, không phải kết quả khảo sát nhà cung cấp hoặc cam kết tương thích mọi runtime. Lockfile dùng để cài đặt tái lập.

| Thành phần | Hiện trạng | Nguồn |
| --- | --- | --- |
| Backend | Java target 17, Spring Boot 3.3.3; JPA/Hibernate, Security, JWT | [pom.xml](../../backend/pom.xml) |
| Mobile | React 19.3.0, React Native 0.88.1, Expo ~58.0.25, TypeScript ~6.0.3 | [package.json](../../mobile/package.json) |
| State/network | Zustand ^4.5.4, Axios ^1.7.5; store gọi REST trực tiếp | [store](../../mobile/src/store/useTaskStore.ts), [API](../../mobile/src/services/api.ts) |
| Cache mobile | AsyncStorage 2.2.0, queue task và focus; không WatermelonDB/SQLite client | [task cache](../../mobile/src/store/taskCacheStorage.ts), [focus outbox](../../mobile/src/services/focusOutbox.ts) |
| Dependency chưa làm chức năng đã mô tả | TanStack Query ^5.51.23 và Reanimated 4.7.1 có trong package; không suy ra đã có query cache/drag-and-drop. Task rollback dùng Animated. | [package](../../mobile/package.json), [TaskCard](../../mobile/src/components/TaskCard.tsx) |
| Database server | Chốt ngày 13/12/2026: Supabase PostgreSQL cho production trên Render, schema riêng orbit; SQLite local/demo giữ nguyên. Không dùng Neon cũ, không tự chuyển dữ liệu hoặc dùng Supabase Auth. Chỉ có cấu hình không chứng minh đã deploy thành công. | [Render/Supabase](../render-deployment.md), [hướng dẫn beta](../beta-readiness.md), [V1](../../backend/src/main/resources/db/migration/V1__orbit_schema.sql), [V2](../../backend/src/main/resources/db/migration/V2__task_offline_mutations.sql) |
| Gemini | Spring RestClient qua REST, JSON schema + parser; `GEMINI_MODEL` mặc định `gemini-3.5-flash-lite`, có thể bị cấu hình môi trường ghi đè. Không có Spring AI/OpenAI adapter. | [AIServiceImpl](../../backend/src/main/java/com/orbit/service/impl/AIServiceImpl.java), [application.yml](../../backend/src/main/resources/application.yml) |

Tên model mặc định không chứng minh key/quota/model khả dụng hoặc chất lượng gợi ý thật. Không đọc hoặc đưa giá trị secret vào tài liệu.

## AI và quyền riêng tư

Chủ dự án đã đổi deadline từ3 lên5 giây; xem [số đo và cấu hình](../gemini-5s-verification-2026-12-05.md). PRD/AC hiện tại là3.0.1; mốc3s trong báo cáo cũ là lịch sử.

Task owner được xác thực; title/notes lọc các dạng PII phổ biến và giá trị hồ sơ owner đã biết trước khi đưa vào executor/provider. Không sửa task gốc. JSON output yêu cầu 3–5 bước, bước đầu 1–4 phút, mọi bước 1–20 phút; preview cho người dùng duyệt. Bulk save cũng giới hạn 1–20 phút nhưng chưa có đầy đủ count/order/title constraints của PRD.

Deadline chờ provider tối đa 5000ms và executor có giới hạn; lỗi/timeout trả heuristic với `isFallback=true`. Chưa có circuit breaker sliding window như đặc tả ban đầu. Bộ lọc PII chưa bảo đảm Zero-PII với mọi văn bản tự do, chưa có ai_logs. Quyết định không bắt buộc Spring AI không loại bỏ các khoảng cách bảo mật/resilience/SLA này.

## Offline và xung đột

Đã có queue cho capture/delete, sửa task, đổi status, tick checklist; focus có outbox riêng. Persist trước gửi; desired-state tick, stable key, version, phân tách account/API và giữ thay đổi để xử lý conflict. `POST /tasks/{id}/mutations` khác thiết kế `/sync/batch-reconcile`; lỗi stale trả 409 cho người dùng chọn local/server, không tự LWW hoặc tự demote với 200.

Bulk thay checklist và quản lý board vẫn cần mạng; không chạy sync nền khi app đã đóng. PRD 3.0 giới hạn phạm vi offline task/focus như trên; không còn yêu cầu mọi mutation board/bulk phải offline ở phiên bản này. Điều đó không miễn kiểm thử không mất dữ liệu cho thao tác đã hỗ trợ. Chi tiết và bằng chứng có trong [báo cáo 04/12](../offline-privacy-hardening-2026-12-04.md); chưa thay cho kiểm thử máy thật.

## Google Calendar

Backend [GoogleCalendarService](../../backend/src/main/java/com/orbit/service/GoogleCalendarService.java) polling với `orbit.google.sync-interval-ms`, mặc định 60000ms; có sync thủ công qua API. OAuth code/PKCE, scope `calendar.app.created`, secondary calendar; không có webhook channel hay WebSocket. Mobile cập nhật dữ liệu bằng REST, không có push tự động từ Google tới UI.

Hai chiều mô tả hướng trao đổi dữ liệu, không đồng nghĩa tức thời. Mặc định 60 giây là chu kỳ scheduler, không phải giới hạn end-to-end: còn thời gian request, refresh UI, kết nối và backend hoạt động. Yêu cầu <1 giây/tức thời của US-08.2/08.3 lịch sử được chuyển sang cân nhắc sau theo PRD 3.0; baseline hiện tại chỉ cam kết sync khi một lượt polling/manual thành công, cần thử dịch vụ thật trước khi nghiệm thu.

## Streak Freeze: chính sách và hành vi thực tế

Nguồn: [StreakServiceImpl](../../backend/src/main/java/com/orbit/service/impl/StreakServiceImpl.java), [test](../../backend/src/test/java/com/orbit/service/StreakServiceTest.java).

- Khởi tạo 1 khiên, tối đa 2. “2-credit” trong blueprint là sức chứa, không phải luôn cấp 2 lúc đăng ký.
- Khi ghi nhận một ngày mới nối tiếp chuỗi, nếu streak mới chia hết cho 3 và chưa đủ 2 khiên thì thêm 1; không cộng lặp cho hoạt động cùng ngày. Ngày được bảo vệ có thể nối chuỗi.
- Tính ngày nghỉ theo ngày địa phương được service xác định, không đơn giản là cứ hết 24 giờ. Đánh giá lúc đọc/ghi streak, chưa có cronjob chạy riêng.
- Nếu số ngày nghỉ chưa bảo vệ nằm trong số khiên còn lại, trừ đúng số khiên, giữ streak và đánh dấu lastProtectedDate; đọc lại không trừ lần nữa.
- Nếu khiên không đủ, code dùng hết khiên và reset streak về 0; hoạt động mới khởi động về 1, giữ XP và kỷ lục. Đây khác AC cũ; AC 3.0 mô tả reset0 rồi hoạt động1 đúng baseline đã chốt. Welcome modal/banner cụ thể chưa được chứng nhận toàn bộ.

Không thay đổi bảng thưởng XP hoặc quy tắc ngày nghỉ trong lần sửa tài liệu này.

## Kiểm tra đợt tài liệu

Đối chiếu trực tiếp manifest, controller, store và service; kiểm tra liên kết local, mã endpoint, số lượng 29 user stories/12 edge cases và `git diff --check`. Không chạy lại bộ test code chỉ vì sửa Markdown. Kết quả test ngày 04/12 được giữ là bằng chứng lịch sử, không đổi thành kết quả test ngày 05/12.
