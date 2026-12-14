# Orbit — deadline Gemini 5 giây — 05/12/2026

## Quyết định và phạm vi

Chủ dự án đã yêu cầu đổi giới hạn chờ thành **5 giây** sau [phép đo 3 giây](gemini-latency-verification-2026-12-05.md). Đây là điều chỉnh yêu cầu được ghi trong PRD/AC **3.0.1**, không phải tuyên bố đã đáp ứng SLA3 giây cũ. Không đổi key, model `gemini-3.5-flash-lite`, schema công khai hay luồng duyệt bước.

## Thay đổi

| Thành phần | Trước | Sau |
| --- | --- | --- |
| Deadline backend | Default và cap3000ms | Default và cap5000ms, kể cả retry |
| Transport Gemini | Connect/read3000ms, outer deadline3s | Connect/read5000ms, outer deadline tổng5s; vẫn hủy request khi hết giờ |
| Cấu hình | Default trong service | `GEMINI_TIMEOUT_MS=5000` trong application.yml/env mẫu; có thể hạ, không vượt cap5s |
| Mobile Axios riêng ai-decompose | 3500ms | 6000ms: ngân sách5s backend +1s cho mạng/response; không phải chờ model6s |
| Tài liệu | Mốc3s còn là ràng buộc hiện tại | AGENTS, PRD/AC, kiến trúc, code standards, README đồng bộ5s; dữ liệu3s giữ lịch sử |

[AIServiceImpl](../backend/src/main/java/com/orbit/service/impl/AIServiceImpl.java), [application.yml](../backend/src/main/resources/application.yml), [API mobile](../mobile/src/services/api.ts). Các file secret không có override timeout; không sửa key/file secret.

Một request có thể retry tối đa một lần khi503 đến sớm, không có Retry-After và còn ≥1000ms. Hai attempt **dùng chung deadline**, không thành hai lần5s. Không retry quota/auth. JSON sai, upstream lỗi hoặc quá deadline vẫn trả heuristic với `isFallback=true`; UI không tự lưu checklist.

## Kiểm thử tự động

| Kiểm tra | Kết quả |
| --- | --- |
| Backend toàn bộ | **92 tests**, 0 failures/errors/skipped |
| TypeScript | `tsc --noEmit` thành công |
| Mobile release regression | **31 tests**, 0 failures |
| ESLint | 0 errors, 35 warnings còn lại |
| Expo Android export | Thành công; chưa phải APK/thiết bị thật |

Hai test deadline mới: model trả JSON hợp lệ sau3200ms vẫn được dùng; cấu hình9000ms với provider chậm vẫn fallback ở cap5000ms. Test retry chung deadline1500ms, cancel giải phóng worker, quota/Retry-After và contract compact→public DTO tiếp tục qua. [AIServiceTest](../backend/src/test/java/com/orbit/service/AIServiceTest.java).

## Kiểm chứng Gemini thật

Đo hai vòng cùng8task Việt/Anh qua API Orbit trên backend mới, dùng account QA riêng, không cache kết quả.

| Lượt | Gemini thật | Fallback | Output đúng schema/thời lượng |
| --- | --- | --- | --- |
| Vòng1 | 6/8 | 2/8 | 8/8 |
| Vòng2 | 6/8 | 2/8 | 8/8 |
| **Tổng** | **12/16** | **4/16** | **16/16** |

**Bảy response API có kết quả Gemini thật đo được hơn3 giây**, vẫn được nhận với deadline provider5 giây; số đo có gồm chi phí HTTP/DB. Median các kết quả thật3065ms, chậm nhất4413ms. Bốn fallback gồm hai lượt chạm ngân sách chờ khoảng5s, một HTTP503 và một HTTP429; không retry429. Không gọi fallback HTTP200 là AI thật.

[JSON số đo đã bỏ task ID/account/token](test-evidence/gemini-latency-2026-12-05/results-5s.json). Thời gian đo qua API gồm một ít chi phí HTTP/DB ngoài provider deadline nên response fallback có thể khoảng5015ms. Mẫu nhỏ theo thời điểm, không chứng minh SLA/P95 chung; không dùng số liệu3s làm bằng chứng cho5s. Bằng chứng cho tác dụng của đổi deadline là các kết quả thật được chấp nhận ở khoảng3–4,4 giây, không phải bảo đảm mọi lượt đều thành công.

## Giới hạn và vận hành

5 giây là ngân sách chờ, không bảo đảm nhà cung cấp luôn trả kết quả hoặc mọi nội dung gợi ý đều đúng ngữ nghĩa. Người dùng vẫn duyệt/sửa bước trước lưu. Thời gian mobile end-to-end chịu thêm kết nối, đồng bộ task cha nếu có và render; không hứa toàn bộ màn hình kết thúc trong chính xác5 giây.

Backend local đã khởi động với deadline5000ms; config mặc định cũng5000ms. Vẫn cần kiểm chứng APK/mạng điện thoại khi release. Trạng thái commit/phát hành xem lịch sử Git; giữ nguyên các thay đổi Android/offline/tài liệu có trước.
