# Orbit — tối ưu độ trễ Gemini — 05/12/2026

> **Đã được thay thế về cấu hình:** Chủ dự án chốt deadline5 giây sau phép đo này. Xem [bản sửa và số đo5 giây](gemini-5s-verification-2026-12-05.md). Các số liệu3 giây bên dưới giữ làm lịch sử.

## Kết luận với deadline lịch sử 3 giây

Đã sửa phần gọi Gemini và kiểm chứng request thật. **Chưa thể kết luận đã loại bỏ tình trạng fallback trong 3 giây.** Lượt đầu đạt 8/8, nhưng các lượt lặp lại có HTTP503 và timeout; không dùng lượt tốt nhất làm kết luận chung.

| Phép đo qua API Orbit | Gemini thật | Fallback | Output đúng count/schema/thời lượng |
| --- | --- | --- | --- |
| Baseline trước lượt này, 8 task | 4/8 | 4/8 | 8/8 |
| Payload gọn + HTTP/2, lượt1 | 8/8 | 0/8 | 8/8 |
| Payload gọn + HTTP/2, lượt2 | 5/8 | 3/8 | 8/8 |
| Bản cuối có retry503, hai lượt | 10/16 | 6/16 | 16/16 |
| Bản cuối 3.5 trong A/B luân phiên model | 4/8 | 4/8 | 8/8 |
| **Tổng đo bản cuối 3.5** | **14/24** | **10/24** | **24/24** |

Median của các lượt Gemini thật ở bản cuối: **2400ms**; chậm nhất trong các lượt thật được chấp nhận: **2849ms**. Median mọi response, gồm fallback: **2784ms**. Baseline có median response2556ms; không khẳng định mọi loại response đều nhanh hơn vì retry503 có thể chờ thêm để tìm kết quả thật. Mỗi phép đo dùng task mới, không có cache kết quả ở Orbit. Đây là mẫu nhỏ theo thời điểm, không chứng minh SLA/P95 production hay quan hệ nhân quả riêng cho từng thay đổi.

Nguồn: [JSON số đo đầy đủ, đã bỏ task ID/tài khoản/token](test-evidence/gemini-latency-2026-12-05/results-3s.json). Model chính vẫn `gemini-3.5-flash-lite`, không sửa key hoặc tự chuyển sang dịch vụ khác.

## Những gì đã sửa

[AIServiceImpl](../backend/src/main/java/com/orbit/service/impl/AIServiceImpl.java):

1. Thay request factory bằng **JDK HttpClient dùng chung, ưu tiên HTTP/2**, có connect/read timeout; một client sống theo service để dùng lại kết nối. Cho phép HTTP fallback nếu server không thương lượng HTTP/2. Không khẳng định client cũ luôn tạo TLS mới ở mỗi request.
2. Yêu cầu **đúng ba bước ngắn** trong giới hạn sản phẩm3–5 bước. Schema nội bộ dùng `steps/a/m/e`, mapper trả lại DTO công khai `suggestedSubtasks/title/estimatedMinutes/energyLevel`; app không cần đổi API. Parser vẫn chấp nhận format cũ. Prompt giữ PII placeholders, input là data, ngôn ngữ, ngân sách thời gian và starter1–4 phút; không cắt title/notes gốc của người dùng.
3. Giới hạn output1024 tokens như guard, không hạ thấp tới mức cố tình cắt JSON. FinishReason/schema/duration sai vẫn fallback, không gắn nhãn AI thật cho dữ liệu chưa hợp lệ.
4. Dùng **một deadline monotonic chung** cho toàn bộ lần gọi. Khi timeout, hủy Future để HTTP request được interrupt/cancel, trả worker cho lần tiếp theo. Không tăng timeout hoặc cộng một deadline mới khi retry.
5. **Tối đa một retry cho HTTP503 đến sớm**, chỉ khi còn ít nhất1000ms, đệm50ms, không có Retry-After và chưa bị cancel. Không retry429/quota, lỗi auth, JSON sai hoặc yêu cầu chờ của provider. Một lần chia bước có thể phát tối đa hai request Gemini khi gặp503; cần tính số attempt này khi vận hành/quota.

Google hỗ trợ JSON Schema nhưng vẫn yêu cầu ứng dụng validate giá trị; có [hướng dẫn structured outputs](https://ai.google.dev/gemini-api/docs/structured-output). Việc chọn ba bước nằm trong phạm vi hiện tại, không đổi sang gợi ý cố định: nội dung vẫn do model sinh theo task. Bảng số đo phân biệt rõ `isFallback` để không lấy HTTP200 của heuristic làm bằng chứng Gemini thành công.

## Đã kiểm tra model khác

Key hiện tại liệt kê các model Flash-Lite, nhưng generate thực tế tới2.5 trả404. Google cũng [nêu giới hạn quyền truy cập2.5 cho dự án mới](https://ai.google.dev/gemini-api/docs/models/gemini-2.5-flash-lite); không chọn model chỉ vì thấy tên trong danh sách.

Dựng backend QA cổng8091 với SQLite riêng, cùng code/client/deadline; đo luân phiên cùng tám task Việt/Anh, đảo thứ tự model theo từng task:

| Model | Gemini thật trong deadline | Median mọi response |
| --- | --- | --- |
| 3.1 Flash-Lite | 4/8 | 2918ms |
| 3.5 Flash-Lite | 4/8 | 2893,5ms |

Chưa có bằng chứng3.1 giải quyết vấn đề tốt hơn nên giữ3.5. Backend QA và database tạm sẽ được dọn; backend chính vẫn chạy phiên bản tối ưu.

## Kiểm thử kỹ thuật

**90 backend tests qua**, không failures/errors/skipped, bao gồm các ca mới:

- Compact provider JSON được map đúng sang response cũ; starter sai và JSON bị cắt không được chấp nhận.
- HTTP server local giữ bốn request đầu; sau khi chúng timeout/cancel, lần kế tiếp vẫn trả được AI thay vì hết worker. Đây là kiểm tra transport thật trên localhost, không chỉ mock Future.
- 503→success được retry;503 lặp chỉ thử thêm một lần; Retry-After được tôn trọng;429 vẫn chỉ một request và không log key/body.
- Retry và response chậm dùng chung deadline; cấu hình test1500ms không bị biến thành3000ms do có hai attempt.
- Các test cũ về PII, fallback, tài khoản, mutation và toàn vẹn dữ liệu vẫn qua.

Lệnh:

```sh
./backend/mvnw -o -f backend/pom.xml test
```

[AIServiceTest](../backend/src/test/java/com/orbit/service/AIServiceTest.java). Frontend không sửa trong lượt này; không ghi31 mobile tests của lượt trước thành kết quả chạy lại. Trạng thái commit/phát hành xem lịch sử Git. Giữ nguyên thay đổi Android/offline/tài liệu và các deletion ngoài phạm vi đã có từ trước.

## Ràng buộc còn phải chốt

[AGENTS.md](../AGENTS.md) tại thời điểm đo yêu cầu deadline3000ms; sau đó chủ dự án đã chốt5000ms. Timeout/fallback vẫn đúng khi provider chưa trả đủ kết quả; không thể đổi source để bảo đảm tuyệt đối một dịch vụ ngoài luôn đáp ứng dưới3 giây.

Chủ dự án đã trả lời đổi sang5 giây. Backend/mobile/test và tài liệu đã cập nhật ở [đợt5 giây](gemini-5s-verification-2026-12-05.md); không dùng số đo3 giây này làm bằng chứng cho cấu hình mới.
