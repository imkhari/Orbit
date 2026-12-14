# Orbit — chốt phạm vi và kiểm thử lại — 05/12/2026

> Báo cáo này ghi đợt chốt phạm vi trước khi thử UI. [Đợt tiếp theo triển khai ba ưu tiên](priorities-verification-2026-12-05.md) có sửa code, 83 test backend/31 mobile và bằng chứng Android/Gemini thật. Các số 80/29 bên dưới được giữ như lịch sử.

> Mốc kiểm chứng mới nhất: [Gemini5 giây](gemini-5s-verification-2026-12-05.md),92 backend/31 mobile tests; không thay số lịch sử trong báo cáo này.

## Căn cứ và thay đổi

Chủ dự án chốt giữ hướng sản phẩm hiện tại, chỉ phát triển thêm tính năng phù hợp, cần thiết và hợp logic. Nền mã kiểm thử là `3eb507a`; đợt này cập nhật tài liệu, **chưa có sửa mã backend/mobile, dependency, migration hoặc dữ liệu ứng dụng**. Trạng thái commit/phát hành xem lịch sử Git.

| Trước | Sau |
| --- | --- |
| PRD 2.1 chỉ chốt công nghệ, chức năng cũ còn được đọc như nghĩa vụ phải làm | PRD/AC **3.0.0** xác định phiên bản hiện tại và gate chất lượng |
| Chronotype, bốn cột/kéo thả, auto-sort toàn Todo, huy hiệu… tiếp tục xuất hiện như thiếu chức năng bắt buộc | Energy thủ công, ba tab/nút, gợi ý một việc là baseline; phần mở rộng chuyển thành cân nhắc sau |
| Board rename/restore, nghỉ focus và lịch sử pause có thể bị hiểu là phải bổ sung ngay | Là ứng viên khi có nhu cầu; không hứa triển khai, không đánh dấu đã có |
| XP +20 và reset ngay1 khác mã nguồn | Baseline ghi +10 task/+5 step/+15 focus đủ điều kiện, chống thưởng lặp; reset0 rồi hoạt động1 |
| Mọi mutation offline và Calendar tức thời còn là cam kết toàn bộ | Baseline giới hạn offline task/focus đang hỗ trợ; board/bulk online; Google có điều kiện polling/manual, không SLA tức thời |
| Đề xuất cũ và tiêu chí hiện tại dễ bị trộn | Lưu đầy đủ PRD/AC trước đây trong archive, giữ 29 ID và ma trận lịch sử có cột phạm vi mới |

Không đổi baseline để xóa lỗi dữ liệu/bảo mật: ownership, WIP=1, lưu local trước network, retry/idempotency, không lẫn account, không thưởng lặp và thông báo đúng vẫn là tiêu chí cốt lõi. Bộ lọc PII chưa chứng minh Zero-PII; security/rate-limit/retention/benchmark vẫn cần rà soát, không tự được ghi đạt.

## Kiểm thử thực hiện lần này

| Kiểm tra | Kết quả | Phạm vi chứng minh |
| --- | --- | --- |
| `./backend/mvnw -o -f backend/pom.xml test` | **80 tests**, 0 failures/errors/skipped | Unit và HTTP integration với database tạm; không sửa database demo. Provider ngoài được mock |
| `tsc --noEmit` trong mobile | Thành công | Kiểm tra type, không chứng minh UI runtime |
| `npm run test:release` trong mobile | **29 tests**, 0 failures | Store/offline/focus regression; storage/network mock theo từng bài |
| `npm run lint` trong mobile | **0 errors, 35 warnings** | Warning còn lại không được gọi là lỗi đã sửa |
| Liên kết, ID stories, Markdown và diff | Kiểm tra sau khi cập nhật tài liệu | Không thay thế kiểm thử hành vi |

Đã chạy lại các ca hiện có về duration20/21, PII provider boundary, idempotent replay, conflict version, WIP, tick nhiều lần, server deletion, account isolation, mất ACK, lỗi storage, restart cache và focus recovery. Không thêm test chỉ để phản chiếu nội dung Markdown.

PostgreSQL giữ kết quả **26 test đã qua ngày 04/12**, không chạy lại trong lượt này vì mã/schema không đổi. Không có cuộc gọi Gemini/Google thật hoặc thao tác UI Android trong đợt kiểm thử tự động này. Không khẳng định đã nghiệm thu tiếng Việt Gboard, font scaling, screen reader, force-close thiết bị thật hoặc mọi nhánh preview.

## Việc còn lại theo baseline mới

1. Chạy và ghi kết quả [M-01…M-08 trong AC](prd/03_USER_STORIES_AC.md): luồng chính, nhiều việc tiếng Việt, preview, focus, offline/force-close, conflict/đổi account, board và trợ năng.
2. Sửa lỗi tái hiện được trong luồng hiện có trước khi mở rộng. Test lần này chưa phát hiện lỗi mới trong phạm vi các assertion hiện có; không suy ra không còn bug.
3. Thử Gemini/Google thật và môi trường clone sạch khi chuẩn bị nộp/release, rà security và build APK theo điều kiện phát hành.
4. Xem nhu cầu thực tế rồi mới chọn tính năng tương lai. Điều chỉnh phạm vi không tự tạo bằng chứng hoặc làm tăng điểm đánh giá.

## Tài liệu chính

- [PRD hiện tại](prd/02_PRD.md)
- [AC hiện tại và checklist Android](prd/03_USER_STORIES_AC.md)
- [Ma trận lịch sử và phạm vi mới](requirements-traceability-2026-12-04.md)
- [PRD lịch sử](prd/archive/02_PRD_v2.1.0.md), [AC lịch sử](prd/archive/03_USER_STORIES_AC_v2.0.0.md)
