# Product Requirements Document — Orbit

Bổ sung 07/12/2026: [AC ghi điểm dừng để quay lại](06_RESUME_NOTE.md).

Bổ sung 07/12/2026: [AC bước nhỏ đã hoàn thành trong tuần](05_WEEKLY_STEPS.md).

Bổ sung 07/12/2026: [Yêu cầu và AC cho “Bước này vẫn khó”](04_STEP_REFINEMENT.md).

| Thông tin | Giá trị |
| --- | --- |
| Phiên bản | **3.0.1 — 05/12/2026** |
| Baseline | Phiên bản sản phẩm hiện tại; nền mã trước thay đổi tài liệu là `3eb507a` |
| Căn cứ | Chủ dự án yêu cầu giữ hướng hiện tại; tính năng tiếp theo chỉ làm khi phù hợp, cần thiết và hợp logic |
| Phê duyệt | Quyết định phạm vi của chủ dự án, chưa phải biên bản nghiệm thu của giảng viên |
| Nguồn nghiệm thu | [AC 3.0.1](03_USER_STORIES_AC.md), [kiểm chứng deadline5 giây](../gemini-5s-verification-2026-12-05.md) |

## 1. Mục tiêu và luồng chính

Orbit giúp người dùng gặp khó khăn khi bắt đầu công việc ghi lại một việc thật, chọn một bước vừa sức, tập trung vào một việc và ghi nhận tiến bộ. Không coi giao diện hoặc tính năng là bằng chứng về hiệu quả điều trị ADHD.

Luồng chính: **Hôm nay → ghi/tìm một việc → xem chi tiết hoặc chia bước → duyệt bước → bắt đầu tập trung → tick bước/hoàn thành → tìm lại tiến độ**. Người dùng có thể ghi nhiều việc và cuộn danh sách; chỉ một việc được DOING tại một thời điểm trên tài khoản.

## 2. Phạm vi phiên bản hiện tại

| Nhóm | Phạm vi chốt | Chưa thuộc cam kết phiên bản này |
| --- | --- | --- |
| Tài khoản | Email/password, đăng ký quay về login với thông báo, validation và phiên tài khoản riêng | Tự đăng nhập ngay sau đăng ký không còn là yêu cầu |
| Onboarding/năng lượng | Giới thiệu ngắn, chọn năng lượng thủ công và thay đổi khi cần | Khảo sát chronotype, suy luận năng lượng tự động theo giờ |
| Hôm nay | Thấy bước tiếp theo hoặc chỉ dẫn bắt đầu; ghi nhiều việc, tìm lại việc và tiếp tục việc đang làm | Dashboard nhiều chỉ số/điểm thưởng cạnh tranh |
| Bảng | Ba tab: chờ làm, đang làm, đã xong; BACKLOG/TODO gộp ở UI, giữ bốn status backend; chuyển bằng nút | Bắt buộc bốn cột riêng, kéo thả hoặc Column entity |
| Board | Chọn/tạo board, icon, giới hạn 5 active, archive và xóa có xác nhận | Theme board, đổi tên/khôi phục board là ứng viên xem xét sau; không tuyên bố UI đã hỗ trợ đầy đủ |
| Ghi/sửa việc | Title, ghi chú, năng lượng, độ khẩn cấp, thời lượng, deadline; chuyển trạng thái/xóa; không ghi đè việc khác | Giữ bàn phím sau mỗi lần ghi không phải yêu cầu bắt buộc |
| Chia bước | Gemini hoặc fallback; preview, sửa/bỏ chọn, chỉ lưu sau duyệt; bước AI đầu 1–4 phút, mọi bước 1–20 phút | Đánh giá thành công chỉ vì provider trả HTTP 200; ép người dùng dùng AI |
| Gợi ý | Chọn năng lượng thủ công, gợi ý một việc vừa sức và ưu tiên hiển thị theo bộ lọc | Bắt buộc tự sắp toàn bộ Todo theo P(T) hoặc dim đúng 65%/35% |
| Tập trung | Một task, checklist, timer, pause/resume, recovery và ghi kết quả phiên | Chu kỳ nghỉ tự động; lịch sử server cho từng lần pause/số phút dừng sớm |
| Động lực | Bước nhỏ +5 XP, task +10 XP một lần; focus hoàn tất ≥25 phút +15 XP; không phạt XP, freeze ban đầu 1/tối đa 2 | Task +20 XP, first-win bonus, âm thanh/hiệu ứng thưởng bắt buộc, bộ sưu tập huy hiệu |
| Offline | Capture, xóa task, sửa task, status, tick checklist và kết quả focus có queue; lưu local trước gửi, retry/idempotency/conflict | Mọi mutation board, bulk thay toàn checklist; sync nền khi app đã đóng |
| Ngôn ngữ/UI | Việt/Anh, nút đổi ngôn ngữ dễ tìm; nền xanh đen, phản hồi dịu, vùng chạm đủ lớn | Thay theme/thiết kế toàn app trong đợt này |
| Google | Tích hợp bổ trợ khi cấu hình OAuth: đăng nhập, Calendar hai chiều polling/manual | Bắt buộc Google để dùng luồng chính; webhook/WebSocket hoặc cập nhật tức thời |

**Phạm vi không đồng nghĩa đã nghiệm thu.** Đăng nhập Google/Calendar có mã và test mock, vẫn cần cấu hình và thử với tài khoản thật. Board rename/restore, nghỉ focus, lịch sử tập trung là ứng viên tương lai, chưa phải kế hoạch triển khai chắc chắn.

## 3. Quy tắc dữ liệu và trạng thái không được bỏ

- Ownership mọi tài nguyên; chuyển tài khoản không làm lẫn task, queue, kết quả focus hoặc phản hồi muộn. Token và secret không nằm trong source/cache thao tác.
- WIP=1 áp dụng toàn tài khoản, xuyên board. Lệnh bị server từ chối phải có phản hồi rõ, dừng focus liên quan và giữ thao tác cần xem lại; không tự chuyển người dùng sang task khác.
- Tick checklist gửi trạng thái đích; retry cùng key không đảo lại tick, không cộng XP lần hai. Task đã xóa không được tái tạo từ queue/receipt.
- Xung đột version được giữ để người dùng chọn thử lại thay đổi local hoặc dùng bản server sau xác nhận. Không âm thầm ghi đè. Cache cũ và local ID phải được xử lý khi nâng phiên bản/sync.
- Mọi bước lưu qua API phải 1–20 phút; bước đầu AI <5 phút. Danh sách người dùng duyệt không bắt buộc giữ đủ 3–5 bước sau khi bỏ chọn; không đánh đồng checklist tự sửa với output AI.
- Hết khiên: giữ XP/kỷ lục; code reset về 0 trước hoạt động mới, hoạt động mới bắt đầu 1. Đánh giá ngày địa phương khi đọc/ghi, tránh trừ khiên lặp; không bắt buộc cronjob riêng.
- Lọc các dạng PII phổ biến trước Gemini và không log raw prompt; giữ nguyên task gốc. Không quảng cáo Zero-PII tuyệt đối khi bộ lọc chưa chứng minh được. Giới hạn của bộ lọc và dữ liệu cache phải được công bố, không coi sửa tài liệu là khắc phục mọi rủi ro riêng tư.
- Thông báo lỗi thân thiện, không lộ stack trace/SQL; lỗi storage không được báo là đã lưu thành công. Không dùng cảnh báo gây áp lực để thúc ép hoàn thành.

## 4. Công nghệ, dữ liệu và endpoint

Spring Boot 3.3.3/Java target 17; Expo ~58.0.25, React Native 0.88.1, TypeScript ~6.0.3. Zustand/Axios/AsyncStorage vận hành state/network/cache. PostgreSQL cho production, SQLite backend local/demo. Gemini qua RestClient, `GEMINI_MODEL` cấu hình; Spring AI/WatermelonDB/model cố định không bắt buộc.

Schema triển khai dùng migration [V1](../../backend/src/main/resources/db/migration/V1__orbit_schema.sql) và [V2](../../backend/src/main/resources/db/migration/V2__task_offline_mutations.sql), không dùng ERD Column/AI_LOGS lịch sử làm schema thật. TaskResponse có syncVersion, server có receipt idempotency. [Kiến trúc hiện tại](../architecture/01_SYSTEM_ARCHITECTURE.md), [quyết định công nghệ](../architecture/02_IMPLEMENTATION_DECISIONS_2026-12-05.md) và [giao thức offline/PII](../offline-privacy-hardening-2026-12-04.md) cung cấp chi tiết.

## 5. Tiêu chí chất lượng và điều kiện trước release

| Tiêu chí | Cách đánh giá | Giới hạn hiện biết |
| --- | --- | --- |
| Luồng chính | Kiểm thử từ ghi nhiều việc tới hoàn thành, mở lại thấy tiến độ | Test unit/integration không thay thế UI end-to-end |
| Offline | Mất mạng/restart/mất ACK/conflict/đổi account không mất intent hoặc thưởng lặp | Bulk checklist và board cần mạng; cần thử force-close trên máy thật |
| AI | JSON/schema, 3–5 bước ở output, thời lượng đúng, preview, fallback khi lỗi | Backend giới hạn chờ tối đa 5000ms; chưa chứng minh P95 end-to-end, chất lượng Gemini thật hoặc circuit breaker sliding window |
| Bảo mật | Owner isolation, session revocation, validation, error masking, kiểm tra secret | Zero-PII tuyệt đối, AI rate limit như thiết kế cũ và chính sách retention/log cần rà riêng, không tự coi đạt |
| Trợ năng/UX | Touch ≥44pt, phản hồi rõ, tiếng Việt/Anh, font scaling, bàn phím, screen reader | Chưa chứng nhận WCAG toàn app hoặc đo hiệu quả với người dùng ADHD |
| Tái lập | Hướng dẫn/env mẫu, dependency lock, test chạy được; backend trước client khi có schema mới | Chưa chứng minh mọi máy clone sạch; không công bố đã production-ready |

Các số P95 cũ (capture ≤100ms, move ≤50ms, board ≤300ms) tiếp tục là mục tiêu đo hiệu năng, không phải kết quả đã đạt. Calendar không còn cam kết tức thời trong phiên bản này: polling mặc định 60 giây là chu kỳ scheduler, không phải SLA end-to-end. Việc đổi phạm vi này được ghi rõ, không báo AC cũ là đã pass.

## 6. Backlog cân nhắc sau

1. Đổi tên/khôi phục board nếu nhu cầu quản lý hiện tại cho thấy cần.
2. Gợi ý nghỉ sau focus và lịch sử thời gian nếu giúp quay lại công việc tốt hơn.
3. Chronotype tự động, drag-and-drop, theme, badges hoặc Calendar push chỉ đánh giá khi có nhu cầu cụ thể.

Tính năng mới cần mô tả khó khăn đang gặp, lợi ích cho luồng chính, mức tăng lựa chọn/thiết lập, AC kiểm chứng được và chi phí bảo trì. Không tự triển khai backlog chỉ để khớp tài liệu cũ.

## 7. Lịch sử thay đổi và nguồn tham chiếu

| Phiên bản | Ngày | Nội dung |
| --- | --- | --- |
| 2.0.0 | Baseline ban đầu | Thiết kế mục tiêu, 29 stories, 12 edge cases; giữ trong Git và bản lịch sử |
| 2.1.0 | 05/12/2026 | Làm rõ công nghệ không bắt buộc, chưa chốt lại phạm vi chức năng |
| 3.0.0 | **05/12/2026** | Chủ dự án chốt hướng sản phẩm hiện tại; điều chỉnh phạm vi, UX và quy tắc thưởng như mô tả trên; đưa mở rộng sang cân nhắc sau, giữ các gate chất lượng |
| **3.0.1** | **05/12/2026** | Chủ dự án đổi ngân sách chờ Gemini từ3 lên5 giây; retry dùng chung deadline, timeout mobile6 giây có buffer transport. Fallback vẫn giữ khi lỗi/quá hạn. |

[Bản PRD lịch sử 2.1.0](archive/02_PRD_v2.1.0.md), [AC lịch sử 2.0.0](archive/03_USER_STORIES_AC_v2.0.0.md), [đối chiếu với đề xuất ban đầu](../requirements-traceability-2026-12-04.md). Bảng lịch sử vẫn lưu những gì khác đề xuất cũ; chỉ AC hiện tại mới là tiêu chí của phiên bản này. Đổi baseline không tạo bằng chứng kiểm thử và không tự tăng điểm đánh giá sản phẩm.
