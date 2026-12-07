# User Stories & Acceptance Criteria — Orbit

Bổ sung 07/12/2026: [AC ghi điểm dừng để quay lại](06_RESUME_NOTE.md).

Bổ sung 07/12/2026: [AC bước nhỏ đã hoàn thành trong tuần](05_WEEKLY_STEPS.md).

Bổ sung 07/12/2026: [Yêu cầu và AC cho “Bước này vẫn khó”](04_STEP_REFINEMENT.md).

| Thông tin | Giá trị |
| --- | --- |
| Phiên bản | **3.0.1 — 05/12/2026** |
| Baseline | [PRD 3.0.1](02_PRD.md), phạm vi chủ dự án đã chốt theo sản phẩm hiện tại |
| Nguyên tắc | Giữ ID của 29 stories để tra cứu; không đổi tên tiêu chí thành bằng chứng đã pass |
| Bản cũ | [AC 2.0.0 lưu nguyên nội dung, chỉ sửa đường dẫn liên kết khi lưu trữ](archive/03_USER_STORIES_AC_v2.0.0.md) |

> **Điều chỉnh 3.0.1:** Chủ dự án đã chốt5 giây thay3 giây. Đây là thay đổi yêu cầu có ghi nhận, không phải tiếp tục tuyên bố đạt SLA3 giây.

## 1. Quy tắc nghiệm thu

- **Cốt lõi:** phải kiểm thử cho phiên bản hiện tại.
- **Bổ trợ có điều kiện:** Google chỉ nghiệm thu khi có cấu hình; không chặn người dùng email chạy luồng cốt lõi. Chưa thử Google thật thì phải ghi chưa xác minh.
- **Cân nhắc sau:** chưa thuộc điều kiện hoàn thành phiên bản này, chưa cam kết triển khai.
- Trạng thái “có code”, “test tự động qua”, “đã thử UI” và “đã thử dịch vụ thật” phải tách biệt. Kết quả nằm trong [báo cáo Gemini5 giây](../gemini-5s-verification-2026-12-05.md).
- Mỗi hàng dưới là AC cho hành vi hiện tại. Scenario lịch sử không áp dụng nếu được thay thế rõ ở đây; không dùng việc đó để xóa lỗi bảo mật hoặc toàn vẹn dữ liệu.

## 2. Register 29 stories và AC hiện tại

### EP-01 — Tài khoản và năng lượng

| ID | Phạm vi | AC quan sát được | Điều chỉnh so với bản đầu |
| --- | --- | --- | --- |
| US-01.1 | Cốt lõi | Email/password hợp lệ tạo tài khoản; có thông báo thành công rồi trở về login, không phát phiên tự vào Home. Login thành công vào đúng workspace. Input sai có phản hồi, login sai không lộ tài khoản tồn tại. Logout/đổi mật khẩu tuân theo revocation; mật khẩu không lưu plain text. | Bỏ auto-login sau register; các tiêu chí bảo mật vẫn kiểm tra riêng, không suy ra BCrypt cost 12 chỉ vì có BCrypt. |
| US-01.2 | Bổ trợ có điều kiện | Google OAuth thành công trả đúng account qua code/PKCE và ticket một lần. Hủy/thiếu cấu hình có đường quay lại; không chiếm email account chưa liên kết. | Không bắt ID-token flow, avatar hoặc tên board đặc biệt; cần Google thật trước khi công bố đã xác minh. |
| US-01.3 | Cốt lõi; phần tự động cân nhắc sau | Người dùng chọn LOW/MEDIUM/HIGH thủ công và đổi lại khi cần; lựa chọn được giữ theo cơ chế settings/profile hiện có. Onboarding không buộc khảo sát chronotype. | Chronotype và tự đổi theo giờ không thuộc phiên bản này; không quảng cáo tự suy luận sinh học. |

### EP-02 — Board

| ID | Phạm vi | AC quan sát được | Điều chỉnh so với bản đầu |
| --- | --- | --- | --- |
| US-02.1 | Cốt lõi | Tạo board có title/icon hợp lệ thuộc owner, chọn được board và chỉ thấy task của board đó; tạo board không làm mất task ở board khác. | Không bắt theme hoặc tạo bốn Column entity. |
| US-02.2 | Cốt lõi | Tối đa 5 board active; khi đủ giới hạn có hướng dẫn archive, backend không chấp nhận vượt giới hạn. Cần kiểm tra cả request đồng thời nếu công bố invariant tuyệt đối. | Không bắt đúng hình thức modal ban đầu; giới hạn dữ liệu vẫn giữ. |
| US-02.3 | Archive cốt lõi; đổi tên/theme/restore cân nhắc sau | Archive không xóa task; board archive có thể tra cứu trong quản lý, không còn xuất hiện như board active. | Chưa yêu cầu UI rename/theme/restore đầy đủ; không hiển thị nút giả không hoạt động. |
| US-02.4 | Cốt lõi | Xóa board cần xác nhận từ khóa theo ngôn ngữ. Hủy không xóa; xác nhận xóa đúng board/task/subtask/receipt của owner, không ảnh hưởng board khác. | Không bắt xóa mọi focus history: có thể giữ lịch sử với task reference null. |

### EP-03 — Ghi nhiều việc và vòng đời task

| ID | Phạm vi | AC quan sát được | Điều chỉnh so với bản đầu |
| --- | --- | --- | --- |
| US-03.1 | Cốt lõi | Ghi hai việc liên tiếp tạo hai bản ghi khác nhau; danh sách cuộn được, không ghi đè; nội dung tiếng Việt có dấu giữ nguyên. Offline lưu local và retry không nhân đôi task. | Có thể đóng bàn phím sau ghi; SLA thao tác cần đo trên máy thật. |
| US-03.2 | Cốt lõi | Mở chi tiết, sửa title/notes/energy/urgency/thời lượng/deadline, lưu rồi mở lại thấy đúng; xóa deadline được. Offline giữ patch khi restart, reconnect gửi lại; conflict giữ intent và cho chọn local/server. | Không bắt deadline badge đúng layout cũ; thông tin cần chỉnh vẫn phải truy cập được. |
| US-03.3 | Cốt lõi | Bảng có ba tab gộp BACKLOG/TODO, DOING, DONE; chuyển bằng nút, đổi tab/tìm lại thấy task đúng chỗ. Hoàn thành task +10 XP một lần; mở lại rồi Done hoặc retry không thưởng lặp. | Không bắt bốn cột/kéo thả/confetti/+20 XP. |

### EP-04 — Chia bước

| ID | Phạm vi | AC quan sát được | Điều chỉnh so với bản đầu |
| --- | --- | --- | --- |
| US-04.1 | Cốt lõi | Output AI hợp lệ có 3–5 bước, bước đầu 1–4 phút, mọi bước 1–20 phút và energy hợp lệ. Provider lỗi/không có key có fallback; suggestions không tự ghi checklist. | Không buộc model cố định hoặc Spring AI. Chất lượng theo task cần kiểm chứng Gemini thật. |
| US-04.2 | Cốt lõi | Preview sửa nội dung/thời lượng, bỏ chọn; chỉ các bước được duyệt mới lưu. API từ chối ngoài 1–20 phút trước khi thay checklist cũ. Khi đang chờ sync, không ghi đè checklist chưa hòa giải. | Người dùng có thể duyệt ít hơn 3 bước; bulk save cần mạng, không được báo đã lưu khi lỗi. |
| US-04.3 | Cốt lõi | Đóng preview không gọi bulk save, checklist cũ không đổi. Đồng bộ task cha nếu cần không được coi là đã duyệt bước. | Giữ ý nghĩa human-in-the-loop; cần UI test riêng. |
| US-04.4 | Cốt lõi | Deadline tổng chờ provider tối đa 5000ms, kể cả retry503; timeout transport mobile6000ms có buffer, lỗi/JSON sai/timeout có heuristic và isFallback=true; UI không bị kẹt loading, không tự ghi bước. Không log raw prompt. | Không coi timeout là circuit breaker; sliding window và SLA end-to-end chưa được chứng minh. |

### EP-05 — Gợi ý theo năng lượng

| ID | Phạm vi | AC quan sát được | Điều chỉnh so với bản đầu |
| --- | --- | --- | --- |
| US-05.1 | Cốt lõi | Đổi energy thủ công, mở gợi ý một việc và có hành động tiếp theo; user vẫn tự chọn được việc khác. | Không bắt tự sắp toàn bộ Todo. |
| US-05.2 | Cốt lõi ở luồng gợi ý | Engine dùng các yếu tố energy/time/urgency để đề xuất; không giả nhận danh sách Bảng đã dùng P(T) toàn bộ. Gợi ý không tự bắt đầu hoặc đổi trạng thái task. | Sắp mọi Todo/persist thứ tự theo công thức là ứng viên tương lai. |
| US-05.3 | Cốt lõi | Lọc/ưu tiên năng lượng có trạng thái chọn rõ; việc lệch filter vẫn nhìn và thao tác được; không làm text mất tương phản. | Không bắt opacity 65%/35%; giữ cách phân biệt nền/viền hiện tại. |

### EP-06 — WIP và tập trung

| ID | Phạm vi | AC quan sát được | Điều chỉnh so với bản đầu |
| --- | --- | --- | --- |
| US-06.1 | Cốt lõi | Chỉ một DOING toàn tài khoản, xuyên board. Bắt đầu việc thứ hai bị từ chối với phản hồi nhẹ; offline local và server conflict không tạo hai việc active; focus bị pause nếu lệnh start bị bác. | Không buộc drag/drop hoặc đúng hai nhịp rung; giữ invariant. |
| US-06.2 | Cốt lõi | Focus chỉ hiển thị một task/bước, timer và checklist; ẩn navigation/capture. Có thể bắt đầu, pause, resume và trở về task. | Chọn 15/25/45 phút hiện có; không buộc duy nhất 25 phút. |
| US-06.3 | Timer/kết quả cốt lõi; nghỉ cân nhắc sau | Hết giờ có phản hồi, ghi kết quả phiên; phiên đủ điều kiện ≥25 phút +15 XP đúng một lần, retry không thưởng thêm. | Chưa yêu cầu SHORT_BREAK/LONG_BREAK, wind chime hoặc chu kỳ nghỉ tự động. |
| US-06.4 | Recovery cốt lõi; lịch sử pause server cân nhắc sau | Thoát/đóng mở app phục hồi trạng thái theo endsAt/remainingSeconds; không trừ XP, task vẫn DOING nếu chưa đổi. Kết quả kết thúc được persist trước network. | Không yêu cầu bản PAUSED/actual_minutes cho mỗi lần thoát; chưa coi AsyncStorage test là đã thử force-close máy thật. |

### EP-07 — Tiến bộ dịu dàng

| ID | Phạm vi | AC quan sát được | Điều chỉnh so với bản đầu |
| --- | --- | --- | --- |
| US-07.1 | Cốt lõi | Step +5 XP/task +10 XP một lần; tick-bỏ tick-tick lại, mất ACK hoặc replay không cộng lặp. Không phạt XP. | Âm thanh, XP bay và first-win bonus chưa thuộc cam kết hiện tại. |
| US-07.2 | Cốt lõi | Ban đầu 1 khiên, cap2; mốc streak mới chia hết cho 3 thêm 1 khiên nếu còn chỗ. Ngày nghỉ đủ khiên được bảo vệ đúng số ngày; đọc lại không tiêu hao lặp. | Tính khi đọc/ghi theo ngày địa phương, không buộc cronjob 24 giờ riêng. |
| US-07.3 | Cốt lõi | Nghỉ quá số khiên: reset về 0, hoạt động mới về 1; giữ XP và kỷ lục, phản hồi không đổ lỗi. | Không buộc modal welcome riêng hoặc lên 1 ngay lúc mở app chưa có hoạt động. |
| US-07.4 | Cân nhắc sau | Chưa có AC phát hành cho bộ sưu tập huy hiệu; chỉ làm sau khi xác nhận nhu cầu, quy tắc và cách lưu. | Không tính badge năng lượng/freeze là milestone đã triển khai. |

### EP-08 — Google Calendar bổ trợ

| ID | Phạm vi | AC quan sát được | Điều chỉnh so với bản đầu |
| --- | --- | --- | --- |
| US-08.1 | Bổ trợ có điều kiện | OAuth đúng account, scope calendar.app.created; tạo lịch riêng, hủy/thiếu cấu hình có thông báo và không chặn luồng email/task. | Không bắt scope rộng calendar.events; chưa chứng nhận consent thật. |
| US-08.2 | Bổ trợ có điều kiện | Sync task deadline/thời lượng tạo hoặc cập nhật event đúng owner, chạy lại không tạo trùng; lỗi giữ dữ liệu và cho retry. | Đồng bộ khi polling/manual; không cam kết <1 giây. |
| US-08.3 | Bổ trợ có điều kiện | Sau Google đổi thời gian, một lượt sync thành công cập nhật deadline đúng task; refresh REST hiển thị giá trị mới. Kiểm tra conflict/timestamp và task đã xóa. | Không yêu cầu webhook/WebSocket hoặc tức thời; polling mặc định 60 giây không phải SLA end-to-end. |
| US-08.4 | Bổ trợ có điều kiện | Disconnect xóa connection/token lưu server, dừng sync; giữ deadline và event Google; liên kết account khác không bị ảnh hưởng. | Không có tùy chọn xóa event; disconnect nội bộ không đồng nghĩa thu hồi mọi quyền Google. |

## 3. AC xuyên luồng và gate chất lượng

| ID | Điều kiện cần kiểm tra |
| --- | --- |
| Q-01 | Dữ liệu owner isolation ở mọi endpoint; auth/refresh/logout/revocation và error masking giữ đúng; không đưa key/token vào Git hoặc log. |
| Q-02 | Chuyển tài khoản khi request đang chạy không nhận task/streak/queue từ account cũ. Cache/task local ID được phục hồi và remap đúng. |
| Q-03 | Mất mạng, restart, timeout, mất ACK và storage thất bại không tạo thông báo thành công giả hoặc làm mất intent; conflict và server deletion có xử lý xác minh. |
| Q-04 | Ngôn ngữ Việt/Anh đổi được từ vị trí dễ nhận biết; task text không bị dịch hoặc mất dấu; lựa chọn ngôn ngữ được giữ khi mở lại. |
| Q-05 | Dark theme, feedback dịu, touch ≥44pt; font lớn/bàn phím/screen reader và loading/empty/error cần kiểm tra thực tế, không chỉ suy từ style. |
| Q-06 | PII thường gặp được lọc trước provider, task gốc giữ nguyên; công bố giới hạn thay vì bảo đảm Zero-PII. Rate limit AI/retention/log và kiểm tra secret vẫn là việc rà soát bảo mật, không được đánh dấu đạt bằng đổi baseline. |
| Q-07 | Hướng dẫn clone/run/env đúng; migrations dùng đúng profile. P95 và Gemini/Google thật cần bằng chứng riêng; không suy từ test mock hoặc timeout. |

## 4. Checklist Android cho lượt kiểm thử thủ công tiếp theo

| Ca | Thao tác | Kết quả cần thấy | Trạng thái lần này |
| --- | --- | --- | --- |
| M-01 | Đăng ký input sai/đúng, đăng nhập và đổi ngôn ngữ | Phản hồi rõ, register về login, ngôn ngữ đồng nhất | Login đúng/sai đã thử Android; đăng ký UI và đổi ngôn ngữ chưa đủ |
| M-02 | Ghi ≥2 việc tiếng Việt, cuộn/tìm/sửa và mở lại | Không ghi đè, đủ dấu và dữ liệu được giữ | Đã ghi nhiều task native, Telex chậm đúng chuỗi; cần bổ sung full edit/reopen và thiết bị thật |
| M-03 | Chia bước, sửa/bỏ chọn, hủy rồi duyệt | Hủy không thay checklist, duyệt lưu đúng bước | Đã thử loading/fallback → duyệt → Focus; sửa/bỏ chọn/hủy chưa thử đủ |
| M-04 | Start/pause/resume/hoàn thành; thử bắt đầu việc thứ hai | WIP=1, đúng timer/checklist, không thưởng lặp | Đã thử start/pause/resume/hoàn thành QA; WIP/reward có test tự động |
| M-05 | Ngắt mạng, sửa/status/tick, force-close, mở lại và reconnect | Intent còn, sync đúng, không đảo tick/nhân đôi | Đã thử API outage: capture, 3 ticks + DONE, force-close/replay; edit có test store |
| M-06 | Hai phiên sửa cùng task; chọn local/server; đổi account khi chờ | Conflict rõ, không ghi đè âm thầm hoặc lẫn dữ liệu | Có test integration/store; chưa thử hai phiên UI thật |
| M-07 | Tạo/chọn/archive/xóa board, cancel xác nhận | Đúng board/owner, không xóa khi hủy | Có integration; chưa chạy thủ công board đầy đủ |
| M-08 | Font lớn, bàn phím, screen reader, network/loading/error | CTA truy cập được, thông tin hiểu được | Đã sửa/đối chiếu ảnh bàn phím; chưa thử đủ font lớn/screen reader |

Các ca chưa chạy không phải đã fail, cũng không được ghi pass từ test tự động. Lượt kiểm thử tiếp theo đã dùng tài khoản QA riêng trên Android; xem [ảnh/bằng chứng và giới hạn](../priorities-verification-2026-12-05.md). Không thay đổi task của tài khoản cá nhân có trước.
