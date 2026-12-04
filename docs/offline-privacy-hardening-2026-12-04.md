# Orbit — micro-step, PII và đồng bộ offline — 04/12/2026

## Phạm vi đã thực hiện

Báo cáo đợt thay đổi từ baseline `a660aae`; trạng thái phát hành/commit xem lịch sử Git. Giữ SQLite cho local/demo và PostgreSQL theo profile hiện có; không chuyển database hoặc gọi Gemini/Google thật trong các bài kiểm thử.

| Hạng mục | Kết quả | Bằng chứng |
| --- | --- | --- |
| Giới hạn micro-step | DTO và service chỉ nhận 1–20 phút; input sai bị từ chối trước khi thay checklist cũ. AI giữ bước đầu 1–4 phút và các bước tối đa 20 phút. | [BulkSubtasksRequest](../backend/src/main/java/com/orbit/dto/request/BulkSubtasksRequest.java), [SubtaskServiceImpl](../backend/src/main/java/com/orbit/service/impl/SubtaskServiceImpl.java), [test HTTP](../backend/src/test/java/com/orbit/security/TaskMutationIntegrationTest.java) |
| Lọc PII trước Gemini | Lọc title/notes tại ranh giới provider; không sửa task gốc, không truyền profile riêng và không log raw prompt. | [AIPiiSanitizer](../backend/src/main/java/com/orbit/service/AIPiiSanitizer.java), [test bộ lọc](../backend/src/test/java/com/orbit/service/AIPiiSanitizerTest.java), [test request provider](../backend/src/test/java/com/orbit/service/AIServiceTest.java) |
| Sửa việc offline | Lưu patch vào cache bền vững trước khi gửi; overlay khi tải lại, phục hồi sau restart, tự gửi lại khi app hoạt động. | [store](../mobile/src/store/useTaskStore.ts), [test mobile](../mobile/tests/task-offline.test.cjs) |
| Chuyển trạng thái offline | Cùng queue/version/idempotency; WIP=1 có guard local, kiểm tra server và giữ lệnh bị từ chối để xem lại. Focus bị pause khi status bị từ chối. | [TaskMutationService](../backend/src/main/java/com/orbit/service/TaskMutationService.java), [store](../mobile/src/store/useTaskStore.ts) |
| Tick checklist offline | Gửi trạng thái đích `completed=true/false`, không gửi thao tác đảo trạng thái có thể chạy hai lần khi retry. | [test HTTP](../backend/src/test/java/com/orbit/security/TaskMutationIntegrationTest.java), [test mobile](../mobile/tests/task-offline.test.cjs) |

## Giao thức đồng bộ và xung đột

`POST /api/v1/tasks/{id}/mutations` nhận `key`, `expectedVersion`, `kind` và đúng payload tương ứng:

- `UPDATE`: `update` chứa các trường cần sửa.
- `STATUS`: `status` là trạng thái đích.
- `SUBTASK`: `subtaskId` và `completed` là trạng thái đích.

TaskResponse bổ sung `syncVersion`. Các đường ghi task/checklist cũ cũng cập nhật version; đường nhận deadline từ Calendar tăng version. Client cũ có thể tiếp tục dùng API cũ, nhưng không có kiểm tra version của giao thức mới.

Server khóa user rồi task, kiểm tra owner và ghi biên nhận trong cùng transaction. Cùng key/payload trả lại kết quả ban đầu; dùng key cho payload/task khác bị từ chối. Gửi lại khi mất ACK không ghi đè lần sửa mới hơn và không thưởng XP lặp. Task đã bị xóa trả 404, không tái tạo từ biên nhận; xóa task/board/account cũng dọn biên nhận tương ứng.

Sai phiên bản trả 409 kèm `STALE_VERSION` và task hiện tại. Checklist đã bị thay trả `CHECKLIST_CHANGED`. WIP dùng lỗi nghiệp vụ riêng. Mobile giữ thay đổi, chặn các lệnh tiếp theo của task đó và cho chọn thử lại thay đổi local trên version mới hoặc tải bản server sau xác nhận bỏ thay đổi. Không tự ghi đè dữ liệu khác thiết bị. Tick vào step đã mất không tự ghép theo tiêu đề; người dùng cần dùng bản server rồi thao tác lại.

Queue được phân tách theo API URL/account, không lưu token; request cũ bị hủy và phản hồi muộn bị chặn khi đổi workspace. Phản hồi streak muộn cũng bị chặn. Local task được remap từ temp ID sang ID server trước khi gửi mutation phụ thuộc. Delete đi trước capture/mutation. Lỗi tạm thời retry với backoff 2–30 giây khi app hoạt động; không đồng bộ nền khi app đã đóng. Lỗi vĩnh viễn/conflict được giữ để xem lại. Server là nơi quyết định XP.

Cache cũ không có `pendingMutations` được đọc như queue rỗng. Mobile hiển thị số thay đổi đang chờ. Bulk thay toàn bộ checklist cần đồng bộ các lệnh cũ trước và vẫn cần mạng. Nếu nội dung task còn sửa chưa đồng bộ, preview dùng fallback local để tránh lấy gợi ý AI từ task cũ trên server.

## Phạm vi bảo vệ PII

Bộ lọc nhận diện email; số điện thoại Việt Nam/quốc tế dạng phổ biến; chuỗi số định danh/thẻ; IBAN; nhãn CCCD/passport/tài khoản; địa chỉ có nhãn hoặc mẫu đường/số nhà; tên có nhãn; tọa độ và IPv4. Giá trị displayName/email/UUID đã biết của owner cũng bị khử, không phân biệt hoa thường. Test có tiếng Việt và nhãn `địa chỉ` Unicode.

Đây là giảm thiểu dữ liệu bằng quy tắc, **không phải bảo đảm Zero-PII**. Tên người khác không có nhãn, địa chỉ tự do, dữ liệu cố tình làm rối có thể lọt; quy tắc thận trọng cũng có thể che nhầm nội dung hữu ích. UI nhắc tránh nhập nội dung nhạy cảm. Chưa triển khai `ai_logs` theo PRD. Cache local và dữ liệu task gốc vẫn chứa nội dung người dùng nhập; bộ lọc này không mã hóa storage. Biên nhận server có snapshot task để replay và tồn tại tới khi task/board/account bị xóa; cần đưa bảng này vào chính sách backup/retention khi vận hành.

## Database và thứ tự triển khai

[V2__task_offline_mutations.sql](../backend/src/main/resources/db/migration/V2__task_offline_mutations.sql) thêm `tasks.sync_version` mặc định 0 và `task_mutations`. PostgreSQL mới chạy V1 rồi V2 bằng Flyway, Hibernate validate. Database đã có lịch sử V1 hợp lệ sẽ được Flyway nâng V2; backup và thử restore trước rollout. Chưa kiểm chứng migration một database PostgreSQL cũ do Hibernate tạo mà chưa có Flyway; không bật baseline tự động.

SQLite local dùng Hibernate update cho cột version và initializer cho bảng biên nhận. Không sửa file database demo trong đợt này. Deploy backend/schema trước mobile mới vì client mới cần endpoint mutations. Nếu backend cũ trả 404 endpoint, mobile xác minh task cha còn tồn tại và giữ thay đổi để xem lại, không xóa nhầm task.

## Kết quả kiểm thử

| Kiểm tra | Kết quả ngày 04/12 |
| --- | --- |
| Backend đầy đủ, SQLite integration + unit | **80 tests**, 0 failures/errors/skipped |
| PostgreSQL local tạm, database mới, Flyway V1/V2 + Hibernate validate | **26 tests**, 0 failures/errors/skipped: TaskMutationIntegrationTest, AccountIsolationTest, AuthLifecycleIntegrationTest |
| Mobile release regression | **29 tests**, 0 failures; bao gồm 13 test store offline dùng Zustand và lớp storage thật với network/storage mock |
| TypeScript | `tsc --noEmit` thành công |
| ESLint | 0 errors, 35 warnings còn lại ở mã hiện có |
| Expo Android | Export bundle thành công; chưa phải APK hoặc kiểm thử thiết bị thật |

Backend kiểm thử biên 20/21/120/0/−1, không thay checklist khi sai; request provider đã khử PII; replay key, stale version, checklist mất, owner scope, WIP, xóa task/dọn receipt, tick idempotent và concurrent completion không cộng XP lặp/mất cập nhật. Mobile kiểm thử offline/restart, overlay, hai tick liên tiếp, mất ACK, chọn local/server, WIP rollback, xác minh 404, lỗi disk, phản hồi đổi tài khoản, remap temp ID và cache cũ.

Lệnh tái lập từ repo:

```sh
./backend/mvnw -o -f backend/pom.xml test
node mobile/node_modules/typescript/bin/tsc --noEmit -p mobile/tsconfig.json
npm run test:release --prefix mobile
npm run lint --prefix mobile
```

PostgreSQL chỉ dùng database test mới/riêng mỗi lượt, role `orbit_test`; không trỏ vào production:

```sh
./backend/mvnw -o -f backend/pom.xml \
  -Dtest=TaskMutationIntegrationTest,AccountIsolationTest,AuthLifecycleIntegrationTest \
  -Dorbit.test.postgres-url=jdbc:postgresql://127.0.0.1:55447/orbit_test_fresh test
```

Trước beta cần thử mất mạng/force-close/đổi tài khoản trên Android thật, trải nghiệm giải quyết conflict và cỡ chữ lớn. Chưa gọi Gemini thật để đo chất lượng/quota, chưa kiểm thử Google thật, chưa benchmark SLA, chưa chứng nhận mọi AC. Xem [bảng đối chiếu đã cập nhật](requirements-traceability-2026-12-04.md) cho các khoảng cách còn lại.
