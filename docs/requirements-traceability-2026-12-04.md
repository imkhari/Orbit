# Đối chiếu Orbit với đề xuất ban đầu — cập nhật bằng chứng 13/12/2026

## Phạm vi và cách đọc

Tổng hợp mới nhất: [chuẩn bị bản nộp và clone sạch](release-readiness-2026-12-13.md).

Bằng chứng bổ sung ngày 13/12: [Google OAuth/Calendar thật](google-calendar-verification-2026-12-13.md),
đã kiểm tra hai chiều và đồng bộ lặp qua API Orbit + giao diện Calendar; luồng
kết nối Android do chủ dự án xác nhận. Các nhận xét provider mock ở bảng lịch sử
bên dưới không phủ nhận đợt kiểm chứng này; vẫn chưa chứng nhận APK/máy thật.

Điều chỉnh theo chủ dự án: PRD/AC3.0.1 dùng deadline Gemini5 giây, mobile transport6 giây; [bằng chứng mới](gemini-5s-verification-2026-12-05.md). Những mốc3 giây trong cột AC cũ là lịch sử, không phải SLA hiện tại.

Bằng chứng bổ sung ngày 05/12: [ba ưu tiên Android/offline/Gemini](priorities-verification-2026-12-05.md), có 83 backend/31 mobile tests và replay native. Không thay các giới hạn lịch sử bên dưới thành đã pass toàn bộ.

**Baseline hiện tại đã được chủ dự án chốt ngày 05/12:** [PRD 3.0.0](prd/02_PRD.md) và [AC 3.0.0](prd/03_USER_STORIES_AC.md). Bảng dưới giữ đối chiếu với [AC ban đầu 2.0.0](prd/archive/03_USER_STORIES_AC_v2.0.0.md), không coi mọi khác biệt cũ là công việc phải làm cho phiên bản hiện tại. Cột phạm vi mới cho biết điều gì còn phải nghiệm thu và điều gì để sau. [Báo cáo lần này](verification-current-scope-2026-12-05.md) ghi thay đổi và kết quả kiểm thử.


Baseline đối chiếu ban đầu là commit `a660aae` trên nhánh `dev`; bảng đã cập nhật theo đợt thay đổi ngày 04/12 cho ba hạng mục micro-step, PII và offline, cùng điều chỉnh tài liệu ngày 05/12. Tài liệu này đối chiếu [Project Brief](prd/01_PROJECT_BRIEF.md), [PRD](prd/02_PRD.md), [29 User Stories/AC](prd/03_USER_STORIES_AC.md), [kiến trúc](architecture/01_SYSTEM_ARCHITECTURE.md) và [AGENTS.md](../AGENTS.md) với mã hiện có.

Đây là bảng ghi nhận khoảng cách, **không phải quyết định bỏ yêu cầu hoặc chứng nhận nghiệm thu**. Chủ dự án đã chốt lựa chọn công nghệ; chưa có rubric chính thức hay biên bản giảng viên nghiệm thu các yêu cầu chức năng/SLA. Cập nhật ngày 05/12: chủ dự án xác nhận công nghệ thiết kế ban đầu không bắt buộc; [PRD 2.1.0](prd/02_PRD.md) đã ghi điều chỉnh, bản 2.0.0 giữ trong Git. Không xử lý merge nhánh. Ba hạng mục ưu tiên đã được người dùng yêu cầu triển khai; các khoảng cách khác giữ nguyên.

- **Có luồng:** đã tìm thấy đường chạy chức năng chính. Không đồng nghĩa mọi câu Gherkin, SLA, UI và tình huống thiết bị thật đều đã đạt.
- **Một phần:** có triển khai nhưng thiếu hoặc khác ít nhất một phần chức năng/AC đáng kể.
- **Chưa có:** chưa tìm thấy triển khai cho yêu cầu cụ thể sau khi đọc các module liên quan. Dependency, comment, tên component hoặc tên test không tự chứng minh chức năng đang được sử dụng.
- **Chưa xác minh:** cần chạy dịch vụ thật, đo hiệu năng, thử người dùng hoặc kiểm tra runtime ngoài bằng chứng đang có. Có thể áp dụng đồng thời với các trạng thái trên.

Bằng chứng gồm mã test đã đọc, [báo cáo ngày 02/12](beta-verification-2026-12-02.md) và [kết quả chạy lại ngày 04/12][HARDENING]. Ngày 04/12 đã chạy backend, mobile và PostgreSQL cho phạm vi ba sửa đổi; không suy rộng thành đã nghiệm thu toàn bộ AC. Ngày 05/12 đã chạy lại 80 test backend và 29 test mobile; PostgreSQL giữ bằng chứng 04/12, chưa chạy lại. Không quy đổi số dòng/test thành phần trăm hoàn thành hay điểm số môn học.

## 1. Các khác biệt lịch sử và cách xử lý theo baseline hiện tại

| ID | Phát hiện | Ý nghĩa khi nghiệm thu | Xử lý theo quyết định phạm vi 05/12 |
| --- | --- | --- | --- |
| GAP-01 | Giới hạn API đã sửa 1–20 phút, có test biên. | AI đầu 1–4 phút; bulk save chỉ lưu bước được duyệt. | Giữ là invariant hiện tại; count 3–5 áp dụng output AI, không ép danh sách đã bỏ chọn. Các validation/title cần kiểm tra theo hợp đồng API, không tự gọi toàn bộ AC đã đạt. |
| GAP-02 | **Đã bổ sung lọc PII trước Gemini:** title/notes được khử email, điện thoại, mã định danh thường gặp, địa chỉ có nhãn/mẫu, vị trí, IPv4 và giá trị hồ sơ owner đã biết. | [PII], [T-PII], [T-AI] xác minh request provider đã lọc, không sửa task gốc. | Giảm rủi ro; **chưa chứng minh Zero-PII** cho mọi tên/địa chỉ tự do, dữ liệu viết tắt hoặc làm rối. Chưa có ai_logs như PRD. |
| GAP-03 | Đã có queue cho sửa task/status/tick, cùng capture/delete/focus. | Test retry/ownership/version/conflict đã qua; cần máy thật. | Phạm vi hiện tại chỉ cam kết các thao tác này; bulk checklist/board online được nêu rõ, không còn bắt “mọi mutation offline” của baseline cũ. Không bỏ các test không mất dữ liệu. |
| GAP-04 | Chọn năng lượng thủ công, chưa chronotype tự động. | Khác US-01.3 cũ. | Đã chốt giữ thủ công; chronotype là ứng viên tương lai, không là lỗi thiếu chức năng của bản hiện tại. |
| GAP-05 | UI ba tab gộp BACKLOG/TODO, chuyển bằng nút; backend bốn status. | Khác Kanban bốn cột/drag-drop cũ. | Đã chốt thiết kế hiện tại; nghiệm thu chuyển trạng thái/tìm lại/WIP, không buộc kéo thả hay Column entity. |
| GAP-06 | Có gợi ý một việc, Bảng chưa xếp mọi task theo toàn bộ P(T). | Khác auto-sort Todo cũ. | Giữ gợi ý và energy filter; auto-sort toàn danh sách để cân nhắc sau. Chất lượng gợi ý vẫn cần kiểm chứng. |
| GAP-07 | Có timer/pause/recovery/kết quả; chưa nghỉ tự động/lịch sử pause server. | Khác US-06.3/06.4 cũ. | Timer/recovery là cốt lõi; nghỉ và lịch sử phút dừng sớm là ứng viên tương lai, chưa cam kết triển khai. |
| GAP-08 | Task +10 XP, chưa milestone badges/hiệu ứng thưởng đầy đủ. | Khác +20 XP/first-win/badges cũ. | Đã chốt +10 task, +5 step, +15 focus đủ điều kiện, chống thưởng lặp; badges/hiệu ứng chưa thuộc bản này. Không sửa XP cũ. |
| GAP-09 | Calendar polling/manual, chưa push. | Đã thử Google thật ngày 13/12 qua API + Calendar UI; xem [báo cáo](google-calendar-verification-2026-12-13.md). | Giữ Google là bổ trợ cấu hình; không còn cam kết tức thời ở baseline hiện tại. Polling 60 giây không phải SLA end-to-end. |

Ba sửa đổi ưu tiên đã có triển khai và kiểm thử [HARDENING]. GAP-01 đã xử lý giới hạn thời lượng; GAP-02 và GAP-03 chỉ được đóng trong phạm vi cụ thể nêu trên, **không phải toàn bộ cam kết PRD**. Các nhãn MoSCoW trong tiêu đề dưới đây là nhãn lịch sử 2.0; phạm vi 3.0 ở cột mới được chủ dự án chốt, không tự ghi lại thành đã pass.

## 2. Ma trận 29 User Stories ban đầu và phạm vi mới

### EP-01 — Authentication & Onboarding — Must Have

| ID | Yêu cầu ban đầu | Hiện trạng mã | Mã/test đối chiếu | Khác biệt với AC 2.0 | Phạm vi 3.0 |
| --- | --- | --- | --- | --- | --- |
| US-01.1 | Email/password, BCrypt, JWT và thông báo đăng nhập chung | Một phần; có thay đổi luồng theo yêu cầu người dùng | [AUTH], [SECURITY], [AUTH-UI], [AUTH-STORE], [T-AUTH], [T-ISOLATION] | BCrypt mặc định của encoder hiện không truyền cost 12. DTO yêu cầu 8–72 ký tự, chưa bắt buộc đủ chữ hoa/thường/số/ký tự đặc biệt như PRD. Register trả User, chuyển về login thay vì phát token và tự vào onboarding. Đây là lựa chọn người dùng đã yêu cầu trong quá trình làm, cần đồng bộ với AC được duyệt, không tự đảo lại luồng. Login sai dùng thông báo chung. | Cốt lõi; register về login |
| US-01.2 | Google sign-in, tạo account/board, hủy luồng, SLA 1.5 giây | Có luồng; đã thử dịch vụ thật trong phạm vi báo cáo 13/12 | [GOOGLE-ID], [GOOGLE-OAUTH], [GOOGLE-UI], [AUTH-UI], [T-ISOLATION] | Có authorization-code/PKCE, ticket một lần, lấy profile và phát session; không phải flow nhận ID token như mô tả. Chưa gán avatar từ Google, không tạo đúng một board tên trong AC, không bảo đảm SLA toàn luồng consent/browser. Mobile đánh dấu onboarding đã xong khi login. Test tự động mock provider; Google thật đã có [nghiệm thu riêng](google-calendar-verification-2026-12-13.md). | Google bổ trợ có điều kiện |
| US-01.3 | Khảo sát chronotype, lưu NIGHT_OWL/BALANCED, tự đổi baseline theo giờ | Một phần | [ONBOARDING], [USER], [AUTH-STORE], [SETTINGS] | Onboarding giới thiệu tính năng và chọn energy thủ công; chưa có chronotype trong entity, khảo sát hai câu hoặc rule theo giờ. Pomodoro preference nằm trong settings local, chưa phải profile server như AC. | Thủ công cốt lõi; tự động để sau |

### EP-02 — Board Management — Must Have

| ID | Yêu cầu ban đầu | Hiện trạng mã | Mã/test đối chiếu | Khác biệt với AC 2.0 | Phạm vi 3.0 |
| --- | --- | --- | --- | --- | --- |
| US-02.1 | Tạo board có icon/theme và đúng 4 column | Một phần | [BOARD-SERVICE], [BOARD-UI], [BOARD-STORE], [BOARD-SCREEN], [SCHEMA] | Có tạo board thuộc owner và chọn icon; UI chưa có chọn theme. Không có entity/table Column; dùng Task.status, Bảng có ba tab. Mốc chuyển board <200ms chưa được đo. | Cốt lõi; không theme/Column |
| US-02.2 | Tối đa 5 active boards, chặn board thứ sáu | Có luồng; phần UX/SLA chưa xác minh đầy đủ | [BOARD-SERVICE], [BOARD-UI], [BOARD-STORE] | Server kiểm tra active count, UI disable nút khi đủ 5 và có chỉ dẫn archive. Đã khóa user row trước count/create và có test concurrentBoardCreationRespectsFiveActiveBoardLimit trên SQLite/PostgreSQL; không suy ra mọi câu UX/SLA đã nghiệm thu. | Cốt lõi; cap5 |
| US-02.3 | Đổi tên/theme, archive và tìm lại/khôi phục board | Một phần | [BOARD-SERVICE], [BOARD-STORE], [BOARD-UI], [T-ISOLATION] | API/store có update; UI hiện có tạo/archive/delete và hiển thị board archived trong quản lý, nhưng chưa có luồng rename/theme/restore đầy đủ trên UI. Không có tab archived riêng như AC. | Archive cốt lõi; rename/theme/restore để sau |
| US-02.4 | Xác nhận gõ XÓA rồi xóa board cùng task/subtask | Có luồng xóa an toàn; khác mô hình dữ liệu | [BOARD-UI], [BOARD-SERVICE], [T-CORE] | Có từ khóa xác nhận theo ngôn ngữ và transaction cleanup. Không có Column để cascade; focus history được giữ với task reference null thay vì xóa theo cascade mù. UI chưa liệt kê số task sắp xóa như edge 11. | Cốt lõi; xóa an toàn |

### EP-03 — Instant Capture & Ticket Life-cycle — Must Have

| ID | Yêu cầu ban đầu | Hiện trạng mã | Mã/test đối chiếu | Khác biệt với AC 2.0 | Phạm vi 3.0 |
| --- | --- | --- | --- | --- | --- |
| US-03.1 | Ghi việc nhanh, optimistic, MEDIUM mặc định, giữ focus | Một phần | [CAPTURE], [TASK-STORE], [HAPTICS], [T-ISOLATION] | Có prepend BACKLOG và lưu/cache chờ sync. QuickCaptureBar gọi Keyboard.dismiss, khác yêu cầu giữ focus cho ý kế tiếp. UI gộp Backlog/Todo. Chưa đo thao tác <3/5 giây hoặc haptic <100ms. | Cốt lõi; không buộc giữ bàn phím |
| US-03.2 | Sửa deadline, energy, thời lượng và hiển thị thân thiện | Có luồng chính; phần hiển thị chưa khớp toàn bộ | [DETAIL], [TASK-STORE], [TASK-SERVICE] | Có date/time picker và API update. Sửa được lưu offline và gửi lại theo phiên bản [MUTATION], [T-OFFLINE]; card đang ưu tiên meta thời lượng/checklist/energy, chưa có deadline badge trên card đúng AC. Description UI/API có giới hạn khác PRD, xem bảng dữ liệu. | Cốt lõi; offline edit |
| US-03.3 | Chuyển 4 cột, drag/drop, hoàn thành +20 XP/confetti | Một phần | [BOARD-SCREEN], [TASK-CARD], [TASK-SERVICE], [T-TASK], [T-CORE] | Backend có 4 status và chống thưởng lặp, UI thao tác bằng nút trên ba tab. Task nhận **+10 XP**, không phải +20. Không có column_id/started_at như AC. Có file celebration nhưng chưa thấy được nối vào luồng hiện tại; không coi file có sẵn là confetti đã chạy. | Cốt lõi; ba tab/nút/+10 |

### EP-04 — AI Task Decomposition — Must Have

| ID | Yêu cầu ban đầu | Hiện trạng mã | Mã/test đối chiếu | Khác biệt với AC 2.0 | Phạm vi 3.0 |
| --- | --- | --- | --- | --- | --- |
| US-04.1 | Gemini sinh 3–5 bước, bước đầu <5 phút, mọi bước ≤20 | Có provider thật trong mẫu thử; chưa benchmark chất lượng | [AI], [AI-UI], [T-AI] | Parser kiểm tra số bước, thời lượng, schema và fallback; gọi REST trực tiếp, model mặc định cấu hình `gemini-3.5-flash-lite` khác thiết kế ban đầu 1.5 Flash/Spring AI; công nghệ cố định đã được xác nhận không bắt buộc ngày 05/12. Động từ đầu câu được nhắc trong prompt, chưa có validator ngữ nghĩa hoặc benchmark chất lượng. Test mock không chứng minh model/key/quota thật; đã có [mẫu Gemini thật 5 giây](gemini-5s-verification-2026-12-05.md), chưa bảo đảm quota/chất lượng dài hạn. | Cốt lõi; cần chất lượng provider thật |
| US-04.2 | Preview, sửa/bỏ chọn và chỉ lưu bước đã duyệt | Có luồng chính; validation thời lượng đã sửa, còn khác biệt khác | [AI-UI], [SUBTASK], [BULK-DTO], [T-SUBTASK], [T-ISOLATION] | Có human-in-the-loop và bulk save (thay toàn bộ checklist vẫn cần mạng). Chưa có UI automation chứng minh mọi nhánh bỏ chọn/hủy. API đã giới hạn 1–20 phút với test biên [T-MUTATION]; title tới 255 và chưa ràng buộc count/order như PRD. Checklist xem ở chi tiết/focus, không phải checklist tương tác đầy đủ trên card. | Cốt lõi; bulk online |
| US-04.3 | Hủy preview không ghi subtask | Có luồng theo mã; cần test UI riêng | [AI-UI], [AI] | Generate trả proposal; chỉ handler chấp thuận mới gọi lưu, close không gọi bulk save. Với task local, mở preview có thể đồng bộ **task cha**; không đồng nghĩa tạo subtask. Chưa kiểm thử UI tự động assert không có bulk request khi đóng sheet. | Cốt lõi; cần UI test |
| US-04.4 | AI timeout/failure có fallback và circuit breaker | Một phần | [AI], [AI-UI], [T-AI] | Có tổng deadline tối đa 5000ms kể cả retry và heuristic fallback; mobile còn có fallback khi không gọi được backend. Chưa có Resilience4j sliding window/open circuit 50%/10 calls/30s. Không đồng nhất “timeout” với “circuit breaker đã triển khai”. | Cốt lõi; timeout/fallback |

### EP-05 — Energy-Adaptive Prioritization — Should Have

| ID | Yêu cầu ban đầu | Hiện trạng mã | Mã/test đối chiếu | Khác biệt với AC 2.0 | Phạm vi 3.0 |
| --- | --- | --- | --- | --- | --- |
| US-05.1 | Chọn energy, lưu currentEnergy và sắp lại Todo | Một phần | [AUTH-STORE], [BOARD-SCREEN], [RESCUE], [ENGINE] | Có chọn/lưu năng lượng và gợi ý một việc theo energy/time. Bộ lọc Bảng là trạng thái riêng, chưa là luồng tự động xếp lại Todo theo energy của user. | Cốt lõi; chọn energy/gợi ý |
| US-05.2 | Sắp danh sách Todo theo P(T)=0.40U+0.45E+0.15C | Một phần | [ENGINE], [TASK-SERVICE], [BOARD-SCREEN], [T-ENERGY] | Công thức backend có test và endpoint prioritized; gợi ý dùng engine. Bảng chỉ đưa energy trùng filter lên trước, chưa nối toàn bộ P(T) vào thứ tự hiển thị/persist và layout spring. | Gợi ý cốt lõi; auto-sort để sau |
| US-05.3 | Độ mờ MEDIUM 65%, HIGH 35%, vẫn chọn được | Một phần, khác thiết kế hiển thị | [TASK-CARD], [BOARD-SCREEN], [ENGINE] | Card lệch filter đổi nền/viền nét đứt, không đặt opacity 65%/35%. Engine có flag isDimmed nhưng UI đang dùng filter riêng. Không tự áp opacity nếu chưa kiểm tra lại contrast và chốt thiết kế. | Filter cốt lõi; không ép opacity |

### EP-06 — WIP Limit & Focus Mode — Should Have

| ID | Yêu cầu ban đầu | Hiện trạng mã | Mã/test đối chiếu | Khác biệt với AC 2.0 | Phạm vi 3.0 |
| --- | --- | --- | --- | --- | --- |
| US-06.1 | WIP=1, rollback và phản hồi nhẹ nhàng | Có invariant và phản hồi; khác tương tác kéo thả | [TASK-STORE], [TASK-CARD], [SCHEMA], [T-AUTH], [T-CORE] | Có guard frontend, unique partial index và test đồng thời; status offline bị WIP từ chối được giữ để xem lại, pause focus và rollback [T-MUTATION], [T-OFFLINE]. Spring rollback dùng React Native Animated; không có drop event/Reanimated drag-and-drop hoặc bằng chứng đúng hai nhịp rung như AC. | Cốt lõi; WIP=1 |
| US-06.2 | Focus chỉ một task, timer/checklist, ẩn navigation/capture | Có luồng chính | [APP], [FOCUS-UI], [TIMER] | Focus là màn riêng, ẩn bottom tabs/capture, có một task và checklist. Chưa có UI E2E xác nhận toàn bộ focus isolation/accessibility; các cấu hình 15/25/45 đã có, không chỉ 25 phút. | Cốt lõi; focus |
| US-06.3 | Hết Pomodoro +15 XP, âm báo và nghỉ 5 phút | Một phần | [TIMER], [FOCUS-UI], [FOCUS-SERVICE], [FOCUS-OUTBOX], [T-FOCUS], [T-AUTH] | Có timer, haptic, log và +15 XP cho phiên ≥25 phút. Chưa có wind chime, SHORT_BREAK/LONG_BREAK và màn chuyển chu kỳ nghỉ. Server dùng isCompleted thay vì status COMPLETED/actual_minutes. | Timer cốt lõi; nghỉ để sau |
| US-06.4 | Thoát sớm lưu PAUSED/actual_minutes và giữ Doing | Một phần | [APP], [FOCUS-STORE], [FOCUS-UI], [FOCUS-ENTITY] | Có pause/resume local và giữ task Doing, không trừ XP. Chưa ghi bản PAUSED/actual_minutes lên server hoặc badge “đã tập trung 10 phút” như AC. | Recovery cốt lõi; pause history để sau |

### EP-07 — Gentle Gamification — Should Have

| ID | Yêu cầu ban đầu | Hiện trạng mã | Mã/test đối chiếu | Khác biệt với AC 2.0 | Phạm vi 3.0 |
| --- | --- | --- | --- | --- | --- |
| US-07.1 | Micro-step +5 XP, pop sound và số XP bay lên | Một phần | [SUBTASK], [STREAK], [HAPTICS], [T-SUBTASK], [T-CORE] | Backend thưởng +5, có cờ chống thưởng lặp, haptic trên luồng checklist. Chưa thấy pop/XP flying animation nối vào luồng hiện tại; mốc DB 100ms chưa đo. | Cốt lõi; thưởng một lần |
| US-07.2 | Freeze giữ streak khi nghỉ một ngày | Có logic; UX chưa xác minh đầy đủ | [STREAK], [T-STREAK], [T-CORE], [SETTINGS] | Có xử lý ngày nghỉ/khiên, tránh tiêu hao lặp, test timezone. Đánh giá khi đọc/ghi streak, không có cronjob riêng. Chưa chứng minh banner lúc mở app đúng mọi câu AC. | Cốt lõi; freeze |
| US-07.3 | Hết shield vẫn giữ XP/kỷ lục và khởi động lại | Một phần | [STREAK], [T-STREAK], [T-CORE], [SETTINGS] | Có logic reset không phạt XP. Khi hết shield, trạng thái có thể về 0 trước hoạt động mới; PRD/AC có câu reset=1 ngay khi quay lại. Chưa có welcome modal/CTA chọn việc nhẹ đúng AC. | Cốt lõi; reset0 rồi hoạt động1 |
| US-07.4 | Mở khóa và lưu bộ sưu tập milestone badges | Chưa có | [USER], [SCHEMA], [STREAK] | Chưa có entity/repository/progress và màn sưu tập badge. Label năng lượng, freeze shield hoặc file celebration không thay cho milestone badge bền vững. | Cân nhắc sau |

### EP-08 — Google Calendar — Could Have

| ID | Yêu cầu ban đầu | Hiện trạng mã | Mã/test đối chiếu | Khác biệt với AC 2.0 | Phạm vi 3.0 |
| --- | --- | --- | --- | --- | --- |
| US-08.1 | OAuth và tạo lịch riêng Orbit Tasks | Có luồng; Google thật đã kiểm chứng phạm vi 13/12 | [GOOGLE-CLIENT], [CALENDAR], [GOOGLE-SETTINGS], [T-ISOLATION] | Có secondary calendar và lưu connection; dùng scope calendar.app.created hẹp hơn calendar.events. Scope hẹp này là baseline AC hiện tại; Google thật đã cấp quyền và tạo lịch trong [báo cáo 13/12](google-calendar-verification-2026-12-13.md). | Google bổ trợ có điều kiện |
| US-08.2 | Tạo/cập nhật event khi đổi deadline, lưu event ID | Một phần | [CALENDAR], [GOOGLE-CLIENT], [T-ISOLATION] | Có tạo/update qua sync, deadline là giờ kết thúc event. Mapping dùng deterministic ID và extendedProperties thay vì field google_calendar_event_id trên Task. Polling/manual sync, chưa chứng minh hoàn tất <1 giây sau sửa task. | Google bổ trợ; không SLA tức thời |
| US-08.3 | Google webhook cập nhật Orbit và WebSocket tới mobile | Một phần về kết quả nghiệp vụ; chưa có cơ chế yêu cầu | [CALENDAR], [GOOGLE-UI], [T-ISOLATION] | Có nhận thay đổi thời gian qua polling, xử lý timestamp và refresh app; chưa có endpoint webhook/channel, xác thực webhook token hoặc WebSocket. Test tự động dùng Google mock; đã sửa thời gian qua Google UI và kiểm tra API nhận đúng trong [báo cáo 13/12](google-calendar-verification-2026-12-13.md). | Google bổ trợ; polling/manual |
| US-08.4 | Ngắt kết nối, bỏ token, giữ deadline/event | Có luồng theo cơ chế hiện tại | [CALENDAR], [GOOGLE-SETTINGS], [GOOGLE-UI] | Có xóa token lưu local server, dừng sync và giữ deadline/event. Không có webhook channel để hủy; chưa có lựa chọn keep/delete events, hiện luôn giữ. Không đồng nhất disconnect nội bộ với thu hồi toàn bộ quyền tại Google. | Google bổ trợ; giữ event |

## 3. Ma trận 12 Edge Cases trong PRD §5.2

| ID | Trạng thái | Bằng chứng và khoảng cách |
| --- | --- | --- |
| EC-01 — Mất mạng khi chia bước | Có fallback; chưa xác minh SLA thiết bị | [AI], [AI-UI], [T-AI]. Backend fallback khi upstream lỗi; mobile fallback khi API không khả dụng. Thời gian end-to-end còn chịu timeout HTTP mobile, không tự suy ra mọi lỗi mạng kết thúc trong 3.5 giây. |
| EC-02 — Việc thứ hai vào Doing | Có invariant; khác UX kéo thả | [TASK-STORE], [TASK-CARD], [T-AUTH]. Unique index bảo vệ server, UI rollback dùng Animated/nút. |
| EC-03 — Nghỉ một ngày, còn shield | Có logic; khác lịch thực thi | [STREAK], [T-STREAK]. Chạy khi truy cập/record activity thay vì cronjob. |
| EC-04 — Nghỉ dài, hết shield | Một phần | [STREAK], [T-STREAK]. Giữ XP/kỷ lục, có reset; mốc 0/1 và welcome modal chưa khớp hoàn toàn. |
| EC-05 — Tiêu đề quá dài | Có xử lý; khác ngưỡng | [TASK-STORE] tách phần sau 100 ký tự sang notes; bảng edge ghi trường hợp >255 rồi lấy 100 ký tự. API title tối đa 255. Cần thống nhất ngưỡng, không coi mọi input dài đều đi qua quick capture. |
| EC-06 — Deadline đã qua | Một phần | [ENGINE], [T-ENERGY] tính urgency=90; chưa có đầy đủ deadline badge/prompt chia nhỏ/dời ngày ở card như AC. |
| EC-07 — Board thứ sáu | Đã kiểm tra concurrency API | [BOARD-SERVICE], [BOARD-UI], [T-ISOLATION]. Khóa user, hai request tranh slot cuối trả 201/409; vẫn cần thử toàn bộ UI. |
| EC-08 — App bị ngắt khi timer đang chạy | Có recovery; khác semantics PAUSED | [FOCUS-STORE], [FOCUS-OUTBOX], [T-RECOVERY]. Dùng endsAt/remainingSeconds và AsyncStorage, không tick SQLite mỗi 5 giây. Timer hết lúc app đóng được phục hồi vào outbox; không tự biến mọi lần restart thành PAUSED như PRD. |
| EC-09 — Task đã xóa, event Google bị sửa | Có xử lý orphan; khác webhook | [CALENDAR], [T-CORE]. Sync xóa event orphan đúng owner, chưa phải webhook trả 200. Chưa bao phủ mọi race với API Google thật. |
| EC-10 — Mở lại task Done | Có nghiệp vụ chống phạt/thưởng lặp | [TASK-SERVICE], [T-CORE], [T-TASK]. Có chuyển lại TODO/BACKLOG, không giảm XP, có cờ thưởng một lần. Khác tương tác drag/drop. |
| EC-11 — Xóa board có task | Có confirm và cleanup; thiếu số lượng | [BOARD-UI], [BOARD-SERVICE], [T-CORE]. Gõ từ khóa XÓA/DELETE; chưa hiển thị số task chưa xong trước xóa. |
| EC-12 — JSON AI lỗi schema | Có fallback; chưa đo parsing SLA | [AI], [T-AI]. Validate/parse trả fallback, test phản hồi không hợp lệ; chưa benchmark <50ms trên tải mục tiêu. |

## 4. Phi chức năng, bảo mật và công nghệ

| ID | Yêu cầu/nguồn | Hiện trạng và bằng chứng | Kết luận |
| --- | --- | --- | --- |
| NFR-01 | PRD §4.1 WatermelonDB/SQLite trên mobile | [TASK-STORE], [FOCUS-STORE], [FOCUS-OUTBOX] dùng AsyncStorage. SQLite backend local không phải SQLite client. | Đã chốt 05/12: WatermelonDB/SQLite client không bắt buộc; AsyncStorage được giữ. Phạm vi offline còn thiếu xem NFR-02. |
| NFR-02 | Mọi mutation offline, sync_queue và giải quyết xung đột | Capture/delete/focus có queue; update/status/checklist nay có outbox bền vững, version và explicit conflict resolution [MUTATION], [T-MUTATION], [T-OFFLINE]. | Đã xử lý ba nhánh được yêu cầu; bulk checklist/board online đã được giới hạn rõ trong PRD 3.0; còn kiểm thử Android thật. |
| NFR-03 | P95 capture ≤100ms, move ≤50ms, board ≤300ms | Có optimistic/cache/haptic nhưng chưa có benchmark P95, thiết bị, cỡ dữ liệu và báo cáo tải tương ứng. | Chưa xác minh; không dùng số timeout làm số đo hiệu năng. |
| NFR-04 | Gemini SLA, Spring AI/Resilience4j | [AI], [POM] có REST client, timeout/executor bounded và fallback; không có dependency Spring AI/Resilience4j. | Spring AI/model cố định không bắt buộc theo quyết định 05/12; còn thiếu circuit breaker theo mô tả và chưa đo SLA. |
| NFR-05 | PII sanitization, zero-PII và ai_logs đã khử | [PII], [T-PII], [T-AI]: lọc nội dung trước executor/provider; task gốc giữ nguyên; không log raw prompt. Chưa có ai_logs. | Có bảo vệ mẫu PII thường gặp; chưa thể chứng nhận zero-PII đối với mọi văn bản tự do — GAP-02. |
| NFR-06 | Ownership, JWT, SecureStore | [SECURITY], [AUTH], [T-AUTH], [T-ISOLATION]. Có session revocation/rotation, owner scope, SecureStore native. Web dùng session trong memory, không phải HTTP-only cookie như PRD nếu web được chấm. | Có phần native/backend; web khác mô tả. |
| NFR-07 | Rate limit AI 20 req/phút trong PRD §5.1 | [RATE] bảo vệ auth endpoints; chưa thấy rate limit tương ứng cho ai-decompose. Bounded executor giới hạn tài nguyên, không phải quota theo tài khoản/phút. | Chưa có giới hạn AI theo cam kết. |
| NFR-08 | PostgreSQL và toàn vẹn dữ liệu | [SCHEMA], production validate, WIP/idempotency index, tests PostgreSQL trong báo cáo 02/12. SQLite giữ local/demo. | Có hỗ trợ và bằng chứng PostgreSQL mới; chưa có kế hoạch nâng cấp DB PostgreSQL cũ. |
| NFR-09 | WCAG AA, touch ≥44, calm theme | Theme/control chung và audit cục bộ đã có; [VERIFICATION] chỉ xác nhận phạm vi cụ thể. | Chưa chứng nhận toàn app, screen reader/font scaling/focus order cần thử. |
| NFR-10 | Haptic latency/60fps và Reanimated drag/drop | [HAPTICS], [TASK-CARD] dùng native Animated cho rollback; chưa đo latency/60fps toàn luồng. | Có feedback, khác engine và chưa xác minh SLA. |
| NFR-11 | TanStack Query làm owner server-state | Dependency tồn tại, không thấy useQuery/useMutation/QueryClient trong app hiện tại; store gọi Axios. | Tài liệu đã cập nhật 05/12: Zustand/Axios là owner hiện tại; không khẳng định TanStack Query đang vận hành. |
| NFR-12 | OKR acceptance ≥80%, retention D14 ≥40%, usage AI ≥65% | PRD có mục tiêu nhưng chưa có dữ liệu nghiên cứu/telemetry/test người dùng đủ hỗ trợ. | Mục tiêu chưa đo, không được ghi như kết quả đạt. |
| NFR-13 | Trải nghiệm iOS/Android | Có code Expo và ảnh/test Android trong báo cáo; chưa có bằng chứng tương đương cho iOS/thiết bị thật. | Chưa xác minh toàn bộ target platform. |
| NFR-14 | Tính tái lập khi giảng viên chạy/chấm | Có hướng dẫn, test và migration; chưa có `.github/workflows` trong baseline. [VERIFICATION] nêu giới hạn email/Google thật và APK. | Cần CI, môi trường mẫu và kịch bản demo. Deploy/APK chỉ bắt buộc khi rubric yêu cầu. |

## 5. Khác biệt mô hình dữ liệu/validation cần đối chiếu

Bảng này tổng hợp các khác biệt quan sát được ở 7 thực thể PRD, không khẳng định mọi constraint đã được kiểm thử bằng cách gửi request trái phép. Cần test validation riêng trước khi gọi chúng là đã nghiệm thu.

| Thực thể | Mã/schema hiện tại | Khác biệt đáng chú ý so với PRD §3.2 |
| --- | --- | --- |
| User | [USER], [SCHEMA], [REGISTER-DTO], [GOOGLE-ID] | Không có chronotype/preferred_pomodoro_minutes trên server. Google-only dùng passwordEnabled=false và hash ngẫu nhiên thay vì password_hash null. BCrypt cost chưa là 12. Chưa lấy avatar từ Google; length/nullability một số cột không giống bảng PRD. Calendar metadata nằm trong bảng connection riêng. |
| Board | [BOARD-ENTITY], [BOARD-DTO], [BOARD-SERVICE] | DTO title 2–50 thay vì 1–40; theme mặc định `sky`, không phải mã HEX; position thay sort_order. Cleanup qua service transaction thay cho mọi FK ON DELETE CASCADE. |
| Column | [SCHEMA], [BOARD-SCREEN] | Không có entity/table Column hoặc column_id. Dùng enum status và unique partial index theo user để giữ WIP=1 xuyên board. |
| Task | [TASK-ENTITY], [TASK-DTO], [DETAIL], [TASK-STORE] | Chưa có is_pinned, column_id và google_calendar_event_id. board_id có thể null ở schema. Description API max 5000/UI 2000, khác PRD 4000; không render Markdown. EstimatedMinutes API max 480 khác PRD 1440; quick capture gán 15 thay vì default 30 trong PRD. |
| Subtask | [SUBTASK-ENTITY], [BULK-DTO], [SUBTASK], [T-MUTATION] | API nay giới hạn 1–20 phút, test HTTP từ chối ngoài biên. Title max255 thay vì min3/max150; list chưa có count/order constraints tương ứng; một số field nullable ở entity. Bước mồi AI 1–4 phút; API checklist tự sửa không ép bước đầu <5 phút. |
| FocusSession | [FOCUS-ENTITY], [FOCUS-SERVICE] | Có durationMinutes/isCompleted/completedAt/clientSessionKey/earnedXp; không có session_type, status RUNNING/PAUSED/CANCELLED và actual_minutes như đặc tả. |
| StreakHistory | [STREAK-ENTITY], [STREAK] | Có current/longest streak, shield cap2, XP/level và lastProtectedDate bổ sung. Khởi tạo 1 shield, cap2 đã được làm rõ trong tài liệu; thiếu milestone badge entity tách biệt. |

Task bổ sung sync_version, migration V2 bổ sung task_mutations để lưu biên nhận idempotency [MUTATION-SCHEMA]. Các bảng RefreshToken, PasswordResetToken, CalendarConnection và task_captures là phần mở rộng triển khai; không phải yêu cầu thiếu chỉ vì ERD cũ chưa vẽ. Cần cập nhật sơ đồ sau khi đã chốt thiết kế.

## 6. Quyết định phạm vi đã chốt 05/12

- Giữ register về login, energy thủ công, ba tab và chuyển status bằng nút.
- Giữ gợi ý một việc; không bắt auto-sort toàn Todo, opacity cố định hay theme.
- Board rename/restore, nghỉ/lịch sử focus và chronotype/badges là ứng viên tương lai.
- XP hiện tại và reset streak 0 trước hoạt động mới được mô tả đúng, không thay dữ liệu.
- Google bổ trợ có điều kiện, polling/manual; không cam kết tức thời ở phiên bản hiện tại.
- Security, ownership, WIP, không mất dữ liệu, idempotency/XP và minh bạch PII vẫn là gate chất lượng; công bố phạm vi không biến chúng thành đã pass.

## 7. Thứ tự làm tiếp

1. Thực hiện checklist Android M-01…M-08 trong AC hiện tại; ghi bằng chứng, sửa lỗi tìm được trước mở rộng.
2. Kiểm chứng Gemini/Google thật khi có cấu hình và tài khoản thử; không lấy test mock làm bằng chứng dịch vụ thật.
3. Rà soát gate bảo mật, benchmark, clean-clone/CI và APK trước release theo phạm vi được nộp.
4. Chỉ chọn ứng viên backlog khi có nhu cầu cụ thể, lợi ích và AC mới; không tự triển khai vì story lịch sử còn ghi Must Have.

## Nguồn mã và kiểm thử

Các liên kết trỏ tới file thật trong repo; đọc test method và assertion thay vì suy từ tên file. Giới hạn kiểm chứng runtime nằm trong [báo cáo 02/12][VERIFICATION].

[AUTH]: ../backend/src/main/java/com/orbit/service/impl/AuthServiceImpl.java
[SECURITY]: ../backend/src/main/java/com/orbit/config/SecurityConfig.java
[AUTH-UI]: ../mobile/src/screens/AuthScreen.tsx
[AUTH-STORE]: ../mobile/src/store/useAuthStore.ts
[T-AUTH]: ../backend/src/test/java/com/orbit/security/AuthLifecycleIntegrationTest.java
[T-ISOLATION]: ../backend/src/test/java/com/orbit/security/AccountIsolationTest.java
[GOOGLE-ID]: ../backend/src/main/java/com/orbit/service/GoogleIdentityService.java
[GOOGLE-OAUTH]: ../backend/src/main/java/com/orbit/service/GoogleOAuthService.java
[GOOGLE-UI]: ../mobile/src/services/google.ts
[GOOGLE-CLIENT]: ../backend/src/main/java/com/orbit/service/GoogleClient.java
[GOOGLE-SETTINGS]: ../mobile/src/components/GoogleAccountSettings.tsx
[ONBOARDING]: ../mobile/src/screens/OnboardingScreen.tsx
[USER]: ../backend/src/main/java/com/orbit/entity/User.java
[SETTINGS]: ../mobile/src/screens/SettingsScreen.tsx
[BOARD-SERVICE]: ../backend/src/main/java/com/orbit/service/impl/BoardServiceImpl.java
[BOARD-UI]: ../mobile/src/components/BoardSwitcherModal.tsx
[BOARD-STORE]: ../mobile/src/store/useBoardStore.ts
[BOARD-SCREEN]: ../mobile/src/screens/BoardScreen.tsx
[BOARD-ENTITY]: ../backend/src/main/java/com/orbit/entity/Board.java
[BOARD-DTO]: ../backend/src/main/java/com/orbit/dto/request/CreateBoardRequest.java
[SCHEMA]: ../backend/src/main/resources/db/migration/V1__orbit_schema.sql
[T-CORE]: ../backend/src/test/java/com/orbit/OrbitCoreBehaviorsIntegrationTest.java
[CAPTURE]: ../mobile/src/components/QuickCaptureBar.tsx
[TASK-STORE]: ../mobile/src/store/useTaskStore.ts
[HAPTICS]: ../mobile/src/services/haptics.ts
[DETAIL]: ../mobile/src/components/TaskDetailModal.tsx
[TASK-SERVICE]: ../backend/src/main/java/com/orbit/service/impl/TaskServiceImpl.java
[TASK-CARD]: ../mobile/src/components/TaskCard.tsx
[T-TASK]: ../backend/src/test/java/com/orbit/service/TaskServiceTest.java
[TASK-ENTITY]: ../backend/src/main/java/com/orbit/entity/Task.java
[TASK-DTO]: ../backend/src/main/java/com/orbit/dto/request/CreateTaskRequest.java
[AI]: ../backend/src/main/java/com/orbit/service/impl/AIServiceImpl.java
[AI-UI]: ../mobile/src/components/AIDecomposeModal.tsx
[T-AI]: ../backend/src/test/java/com/orbit/service/AIServiceTest.java
[SUBTASK]: ../backend/src/main/java/com/orbit/service/impl/SubtaskServiceImpl.java
[SUBTASK-ENTITY]: ../backend/src/main/java/com/orbit/entity/Subtask.java
[BULK-DTO]: ../backend/src/main/java/com/orbit/dto/request/BulkSubtasksRequest.java
[T-SUBTASK]: ../backend/src/test/java/com/orbit/service/SubtaskServiceTest.java
[ENGINE]: ../backend/src/main/java/com/orbit/service/engine/EnergyPrioritizationEngine.java
[RESCUE]: ../mobile/src/components/RescueModal.tsx
[T-ENERGY]: ../backend/src/test/java/com/orbit/service/EnergyPrioritizationEngineTest.java
[APP]: ../mobile/App.tsx
[FOCUS-UI]: ../mobile/src/screens/FocusScreen.tsx
[TIMER]: ../mobile/src/components/FocusTimer.tsx
[FOCUS-STORE]: ../mobile/src/store/useFocusStore.ts
[FOCUS-OUTBOX]: ../mobile/src/services/focusOutbox.ts
[FOCUS-SERVICE]: ../backend/src/main/java/com/orbit/service/impl/FocusSessionServiceImpl.java
[FOCUS-ENTITY]: ../backend/src/main/java/com/orbit/entity/FocusSession.java
[T-FOCUS]: ../backend/src/test/java/com/orbit/service/FocusSessionServiceTest.java
[T-RECOVERY]: ../mobile/tests/focus-recovery.test.cjs
[STREAK]: ../backend/src/main/java/com/orbit/service/impl/StreakServiceImpl.java
[STREAK-ENTITY]: ../backend/src/main/java/com/orbit/entity/StreakHistory.java
[T-STREAK]: ../backend/src/test/java/com/orbit/service/StreakServiceTest.java
[CALENDAR]: ../backend/src/main/java/com/orbit/service/GoogleCalendarService.java
[RATE]: ../backend/src/main/java/com/orbit/security/AuthRateLimitFilter.java
[POM]: ../backend/pom.xml
[REGISTER-DTO]: ../backend/src/main/java/com/orbit/dto/request/RegisterRequest.java
[VERIFICATION]: beta-verification-2026-12-02.md

[HARDENING]: offline-privacy-hardening-2026-12-04.md
[PII]: ../backend/src/main/java/com/orbit/service/AIPiiSanitizer.java
[T-PII]: ../backend/src/test/java/com/orbit/service/AIPiiSanitizerTest.java
[MUTATION]: ../backend/src/main/java/com/orbit/service/TaskMutationService.java
[MUTATION-SCHEMA]: ../backend/src/main/resources/db/migration/V2__task_offline_mutations.sql
[T-MUTATION]: ../backend/src/test/java/com/orbit/security/TaskMutationIntegrationTest.java
[T-OFFLINE]: ../mobile/tests/task-offline.test.cjs
