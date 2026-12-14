# Orbit — triển khai ba ưu tiên đầu — 05/12/2026

> Cập nhật sau: chủ dự án đã chốt Gemini5 giây; [kiểm chứng5s](gemini-5s-verification-2026-12-05.md) có92 backend/31 mobile tests và số đo mới. Các mốc3s/83 tests bên dưới giữ làm lịch sử.

> Đợt tiếp theo đã tối ưu transport/payload/retry Gemini và chạy90 backend tests: [báo cáo độ trễ](gemini-latency-verification-2026-12-05.md). Các số83/31 và lượt model ở đây được giữ như lịch sử.

## Phạm vi và kết luận

Kiểm thử luồng Android bằng tài khoản QA riêng, kiểm tra offline/toàn vẹn dữ liệu và gọi Gemini thật bằng task mẫu. Không thao tác task cá nhân có trước; tài khoản cá nhân được đăng xuất trên máy ảo để dùng QA, dữ liệu cũ giữ nguyên. Không thêm tính năng sản phẩm mới, không deploy; trạng thái commit/phát hành xem lịch sử Git. Các cập nhật phạm vi PRD/AC của lượt trước được giữ lại.

| Ưu tiên | Đã thực hiện | Kết luận/giới hạn |
| --- | --- | --- |
| Luồng Android | Login QA, nhiều việc, ghi task native, preview/loading/fallback, duyệt bước, focus start/pause/resume, hoàn thành; tìm và sửa double-resize khi bàn phím mở | Nút lưu đã hết bị cắt, có ảnh trước/sau. Chưa chứng nhận toàn bộ UI, thiết bị thật hoặc screen reader |
| Offline | Capture lúc API tắt; force-close/mở lại và sync một bản. Tick ba bước + DONE khi API tắt; force-close/replay; kiểm tra XP. Bổ sung hai test lỗi disk và sửa rollback | Native server trước/sau xác nhận đúng thứ tự và XP; conflict hai thiết bị và account-switch được kiểm tra tự động, chưa làm hai thiết bị thật |
| Gemini thật | Ba lượt cùng bộ 8 task Việt/Anh, thêm 3 ca phân loại; chẩn đoán provider; cải thiện prompt, fallback theo thời gian và phân loại tiếng Việt | Schema/fallback vẫn an toàn; độ trễ provider chưa ổn định dưới deadline 3 giây. Không đánh dấu AI thật luôn đạt |

## 1. Sửa lỗi và bằng chứng Android

### Bàn phím che/cắt vùng nhập

Khi mở capture trên Android, cửa sổ native đã resize vì IME, nhưng root KeyboardAvoidingView lại trừ chiều cao bằng behavior=height. Kết quả vùng nội dung chỉ còn phần nhỏ, nút Save task bị cắt dù màn hình còn khoảng trống lớn.

- [App.tsx](../mobile/App.tsx): chỉ bật KeyboardAvoidingView padding trên iOS; Android dùng resize của cửa sổ.
- [TaskDetailModal](../mobile/src/components/TaskDetailModal.tsx): áp dụng cùng cách xử lý. Native ReactModalHostView của dependency hiện có đã đặt SOFT_INPUT_ADJUST_RESIZE, tránh bù trùng trong modal.
- Đã nhìn lại capture Android với bàn phím mở: thấy đủ input/Save task/Cancel và lưu được task lên server. Modal đã đổi cùng cơ chế, nhưng còn cần thử toàn bộ nhánh editor/font lớn.

| Trước sửa | Sau sửa |
| --- | --- |
| ![Nút lưu bị cắt](test-evidence/priorities-2026-12-05/keyboard-before.png) | ![Nút lưu hiện đầy đủ](test-evidence/priorities-2026-12-05/keyboard-after.png) |

### Luồng quan sát được

Tài khoản QA được tạo qua API; UI kiểm chứng login sai có thông báo chung, login đúng sau khi chọn bàn phím English cho email/password. Gboard Telex có thể biến email gõ tự động thành chữ có dấu, không coi đó là account không tồn tại. Chưa thử đăng ký đầy đủ qua UI.

Task native đầu tiên được đối chiếu ở server. Task tiếng Việt thứ hai được tạo khi backend tắt, có badge Saved on this device và tồn tại sau restart/reconnect. Automation đổi IME rồi gõ ngay đã làm mất chữ đầu trong câu mẫu; vì vậy không dùng ca đó để chứng nhận toàn bộ khả năng nhập Gboard. Kiểm tra lại với IME đã ổn định và gõ từng phím chậm tạo đúng **Học tiếng Việt** trong input ([ảnh](test-evidence/priorities-2026-12-05/telex-draft.png)); đã bấm Save task và xác minh server nhận đúng một bản chuỗi này ([kết quả](test-evidence/priorities-2026-12-05/native-vietnamese.json)). Không sửa TextInput chỉ từ lần automation đổi IME. Vẫn cần Gboard trên thiết bị thật trước release.

Preview đi từ Planning your steps sang ba bước Quick suggestions, mỗi bước đúng giới hạn. Start this step lưu checklist rồi vào Focus: không bottom tabs, có timer 03:00, quan sát đếm xuống 02:54; Pause giữ 02:15 và Resume hoạt động. Hoàn thành từng bước và task qua UI lúc API tắt đã được xác minh bằng dữ liệu server sau replay.

[Preview](test-evidence/priorities-2026-12-05/preview.png) · [Focus](test-evidence/priorities-2026-12-05/focus.png).

### Môi trường Expo

Máy ảo Medium_Phone/Expo Go có lần ANR với lý do **Input dispatching timed out — Application does not have a focused window**. Đã cold boot giữ dữ liệu; các lần force-stop sau đó có lúc deep link chưa đưa app lên, mở từ Expo Home → Recent history tiếp tục được. Không có căn cứ quy mọi lỗi này cho business logic Orbit; cũng không được bỏ qua khi công bố app ổn định. Chưa build APK hoặc thử điện thoại thật trong đợt này.

## 2. Offline và toàn vẹn dữ liệu

### Hai lỗi disk đã tái hiện và sửa

| Ca | Trước sửa | Sau sửa |
| --- | --- | --- |
| Xóa việc khi storage không ghi được | Task/pending edits bị bỏ khỏi state dù yêu cầu xóa chưa lưu bền vững | Chờ ghi cache trước sync; lỗi thì khôi phục task, queue edit và hiện thông báo giữ lại việc; không gửi DELETE |
| Chọn bản server khi storage không ghi được | Hàng đợi local bị bỏ trong state dù thao tác giải quyết conflict thất bại | Khôi phục intent/blocked commands để xem lại; trả false, không báo đã hòa giải thành công |

[useTaskStore](../mobile/src/store/useTaskStore.ts), [test hồi quy](../mobile/tests/task-offline.test.cjs). Hai test mới ban đầu fail (29/31 pass), sau sửa 31/31 pass. Có kiểm tra không làm mất bản server khi disk lỗi online, không chỉ giả mất mạng.

### Replay Android thực tế

Backend local được tạm dừng để giả mất API, Metro vẫn chạy. Không phải thử radio offline toàn thiết bị. Tài khoản QA có một task tiếng Việt đã sync capture đúng một bản, checklist ba bước đã lưu và trạng thái DOING. Tắt API, resume/tick ba bước và Complete task; UI báo **4 changes saved on this device**. Force-stop app, khôi phục API, đo server trước mở app rồi mở lại qua Expo history.

| Mốc | Trạng thái | Bước hoàn thành | XP | syncVersion |
| --- | --- | --- | --- | --- |
| API đã bật, app chưa mở lại | DOING | 0/3 | 0 | 2 |
| Sau mở lại/replay | DONE | 3/3 | 25 | 6 |
| Đọc lại sau sync | DONE | 3/3 | 25 | 6 |

25 XP = ba bước ×5 + task ×10; không phải thưởng phiên focus 25 phút. Phiên dùng bước ngắn, không đợi 25 phút. Capture count của task native vẫn 1. [Dữ liệu quan sát](test-evidence/priorities-2026-12-05/native-offline-replay.json), [ảnh bốn thay đổi chờ](test-evidence/priorities-2026-12-05/offline-mutations.png).

Các test sẵn có tiếp tục bao phủ mất ACK, hai tick true/false, cache cũ, temp ID, deleted task, WIP/conflict local/server, ownership và phản hồi muộn khi đổi account. Không suy từ test mock rằng đã chạy hai máy thật hoặc mọi ca disk trên thiết bị thật.

## 3. Chất lượng Gemini

### Thay đổi

[AIServiceImpl](../backend/src/main/java/com/orbit/service/impl/AIServiceImpl.java):

- Prompt yêu cầu chỉ làm một phần khởi động, dùng tài liệu/công cụ thực sự được nhắc tới, cân đối tổng phút với ngân sách ghi trong notes, starter LOW energy.
- Fallback nhận draft/compose; sửa ranh giới từ Unicode để “ôn” không khớp trong “không”; dọn bàn học được phân loại dọn dẹp trước học; chuẩn bị giấy tờ có gợi ý riêng thay vì ôn bài.
- Fallback điều chỉnh thời lượng cho ngân sách rõ kiểu “chỉ có 10 phút”/“I have 15 minutes”, giữ ba bước và mỗi bước ≥1, starter <5. Không đọc nhầm ngày 10/12 thành số phút. Chưa xử lý mọi cách diễn đạt; ngân sách dưới ba phút không thể chứa ba bước nguyên phút, vẫn giữ starter plan chuẩn và cần cải thiện cách giải thích nếu mở rộng.
- Log lỗi upstream chỉ ghi HTTP status hoặc loại timeout, không log body/key/prompt. Test quota429 xác nhận fallback và không lộ nội dung provider.

Giữ nguyên model cấu hình và deadline tối đa 3000ms. Không thay key, tăng timeout hoặc tự retry hàng loạt khi provider chậm.

### Đo thật, không thay bằng test mock

| Lượt | Model thật | Fallback | Output đúng schema/count/thời lượng từng bước |
| --- | --- | --- | --- |
| Trước sửa, 8 ca | 4/8 | 4/8 | 8/8 |
| Sau prompt, 8 ca | 2/8 | 6/8 | 8/8 |
| Sau ngân sách fallback, 8 ca | 0/8 | 8/8 | 8/8 |
| Sau sửa phân loại, chỉ 3 ca liên quan | 1/3 | 2/3 | 3/3 |

Bộ mẫu gồm TOPIK, viết báo cáo, dọn bàn học, sửa nút React, giấy tờ đăng ký, task mơ hồ và hai task English. Đây là mẫu nhỏ theo thời điểm, **không phải benchmark thống kê và không chứng minh prompt làm tăng tỷ lệ model thành công**. Nhiều ca cuối chạm deadline; logs cũng có lỗi upstream ở lượt trước, chưa quy toàn bộ cho quota.

Cải thiện có thể kiểm tra: fallback task 10 phút trước tổng29, sau tổng10; IELTS 15 phút trước fallback29, sau15. Fallback dọn bàn học nay bắt đầu chọn góc dọn, giấy tờ nay bắt đầu danh sách yêu cầu. Kết quả thật từng có bước cụ thể theo TOPIK/đồ trên bàn; vẫn có suy đoán công cụ như browser, không coi ngữ nghĩa luôn đúng.

Một request chẩn đoán riêng dùng đúng cấu hình runtime và prompt ngắn trả HTTP200/STOP sau **5691ms**. Chỉ request chẩn đoán cho phép chờ tới8 giây; application vẫn giữ deadline3 giây. Google mô tả [Gemini 3.5 Flash-Lite mặc định minimal thinking](https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/gemini/3-5-flash-lite); điều đó không phải bảo đảm SLA3 giây. Chưa đổi model/thinking dựa trên suy đoán.

[Toàn bộ output mẫu đã bỏ task ID/tài khoản/token](test-evidence/priorities-2026-12-05/gemini-samples.json). Các task benchmark thuộc QA đã dọn; giữ các task native để xem luồng. Không gửi task cá nhân thật hoặc PII thật ra provider.

## 4. Audit ADHD UI trong phạm vi đã đọc

| Bước theo skill | Kết quả | Giới hạn |
| --- | --- | --- |
| Tương phản | Cặp chữ/CTA chính đã tính đạt | Không chứng nhận mọi component/pressed/disabled/overlay |
| Touch target | Controls chung/checkbox/modal đã đọc có target ≥44dp; CTA chính48dp | Chưa đo mọi target qua screen reader hoặc font lớn; không đồng nhất toàn bộ với Material48dp |
| Haptics | Handler dùng Light/Medium/Success/Warning, guard native và setting | Chưa đo latency hoặc rung trên phần cứng thật |
| Edge states | Có empty hướng dẫn, loading preview, fallback, WIP/queue logic; offline native có badge và replay | WIP hai task/conflict đo bằng integration/store, chưa tái hiện đầy đủ hai máy UI |

| Cặp foreground/background | Ratio | Đánh giá |
| --- | --- | --- |
| Text #F8FAFC / canvas #0F172A | 17.06:1 | Đạt chữ thường |
| Muted #94A3B8 / surface #1E293B | 5.71:1 | Đạt chữ thường |
| Accent #38BDF8 / surface #1E293B | 6.83:1 | Đạt chữ thường |
| CTA ink #0F172A / accent #38BDF8 | 8.33:1 | Đạt chữ thường |
| Input outline #64748B / canvas #0F172A | 3.75:1 | Đạt ngưỡng non-text |
| Border #334155 / surface #1E293B | 1.41:1 | Viền trang trí không đủ nếu dùng làm dấu hiệu tương tác duy nhất; cần audit tiếp theo từng control |

Không nâng kết quả audit cục bộ thành chứng nhận WCAG toàn app hoặc bằng chứng hiệu quả y khoa với ADHD.

## 5. Verification gate và việc còn lại

- Backend **83 tests** qua, không failure/error/skipped.
- Mobile **31 tests** qua; TypeScript noEmit qua.
- ESLint **0 errors, 35 warnings**; export Android thành công. Không đổi dependency.
- PostgreSQL giữ bằng chứng26 test ngày04/12, không chạy lại vì lần này không đổi schema/giao thức mutation backend. Backend83 hiện tại có SQLite integration.
- Kiểm tra diff/links/artifact không chứa key/token; trạng thái commit/phát hành xem lịch sử Git.

Ưu tiên còn lại: thử APK/điện thoại thật với Gboard, font lớn, screen reader và lifecycle; thử conflict/account-switch UI trên hai phiên; kiểm tra Gemini ở môi trường mạng triển khai để đánh giá khả năng đáp ứng3 giây. Không gọi ba nhóm kiểm thử “đạt toàn bộ” vì vẫn còn các giới hạn nêu trên.
