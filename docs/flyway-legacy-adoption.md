# Tiếp nhận schema PostgreSQL cũ vào Flyway

Quy trình này dành riêng cho schema Orbit đã có toàn bộ bảng/cột tương đương
V1–V3 nhưng do Hibernate tạo, chưa có `flyway_schema_history`. Database mới
vẫn chạy migration bình thường. Không sửa V1–V3 và không bật baseline tự động.

## Điều kiện trước khi chạy

1. Xác nhận đúng project, branch, direct hostname và database. Thử trên nhánh
   Neon riêng từ đúng parent trước; không dùng pooled hostname cho công cụ này.
2. Dừng các tiến trình có thể ghi vào database trong cửa sổ tiếp nhận schema.
3. Backup bằng `pg_dump -Fc`, giữ file riêng ngoài Git, quyền 600; phục hồi thử
   trên PostgreSQL cô lập và đối chiếu dữ liệu. Không chỉ kiểm tra file tồn tại.
4. Có JDK 17+, Maven wrapper và quyền tạo schema/index/FK trên database đích.
   Export `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` trong shell riêng; không đưa
   password vào URL/command line. Không bật shell tracing hoặc in toàn bộ env.

## Chạy kiểm tra và áp dụng

Từ root repository, với env đã trỏ tới **nhánh thử**:

```bash
bash scripts/adopt-legacy-postgres.sh check <direct-host> <database>
```

`check` tạo schema tham chiếu từ SQL V1–V3, thử bổ sung phần thiếu và **rollback
toàn bộ DDL**. Vì vậy check vẫn cần quyền DDL, nhưng không lưu thay đổi.
Khi backup đã phục hồi kiểm chứng và không còn writer:

```bash
export ORBIT_ADOPTION_BACKUP_CONFIRMED=yes
bash scripts/adopt-legacy-postgres.sh apply <direct-host> <database>
unset ORBIT_ADOPTION_BACKUP_CONFIRMED
```

Công cụ kiểm tra host/database khớp chính xác URL; từ chối pooled URL, credential
trong URL, schema override, thiếu xác nhận backup hoặc schema không đúng. Nó so
sánh danh sách bảng, kiểu/độ dài/nullability/default/collation cột, PK/unique/FK
và cấu trúc index. Tên key Hibernate khác tên migration được coi là tương đương;
CHECK enum cũ được giữ. `timestamp(6) with time zone` tương đương độ chính xác
microsecond mặc định, không ALTER cột. [Kiểu thời gian PostgreSQL](https://www.postgresql.org/docs/18/datatype-datetime.html).

Chỉ năm index owner/task/focus và ba FK user của calendar/refresh/reset được bổ
sung khi thiếu. Không UPDATE/DELETE hàng dữ liệu. FK orphan, type/default lệch,
index sai hoặc key thiếu khác kế hoạch đều làm rollback và từ chối baseline.
Dữ liệu cả 11 bảng được kiểm tra count và fingerprint theo UTC trước/sau.

Sau khi schema khớp, công cụ commit DDL bổ sung, gọi **Flyway baseline V3** rồi
validate. Các migration ≤3 được xem là đã có; không chạy lại V1 trên bảng cũ.
[Ngữ nghĩa baseline của Flyway](https://documentation.red-gate.com/flyway/reference/commands/baseline).
Không tự chạy migration tương lai. Nếu xuất hiện SQL V4+, công cụ dừng để xem
lại kế hoạch. Production vẫn `ddl-auto=validate`, `baseline-on-migrate=false`.

DDL bổ sung và baseline là hai giao dịch: nếu baseline bị lỗi sau khi DDL đã
commit, giữ maintenance window, kiểm tra nguyên nhân và chạy lại cùng công cụ.
Các index/FK hợp lệ được tái sử dụng; không tự xóa history hoặc dùng `repair`.
Nếu cần phục hồi, restore backup vào database/branch mới và kiểm chứng trước
khi chuyển kết nối; không chạy lệnh restore ghi đè database đang hoạt động.

## Bằng chứng ngày 13/12/2026

| Đích | Kết quả |
| --- | --- |
| Nhánh thử `orbit-flyway-adoption-20261213` / `br-still-river-azmg7fgy` | Check rollback, apply baseline V3, validate, chạy lại an toàn |
| Nhánh gốc `production` / `br-polished-sky-azbdmrkw` | Sau khi chủ dự án chọn dùng nhánh gốc: backup + phục hồi thử, check, bổ sung 5 index/3 FK và baseline V3 thành công |
| Bảo toàn dữ liệu | Fingerprint 11 bảng khớp trước/sau; 2 users, 6 boards, 8 tasks, 8 subtasks, 2 streak histories; các bảng còn lại rỗng |
| Backup | File riêng `scratch/private-backups/neon-2026-12-13-before-flyway.dump`, quyền 600, Git ignore; phục hồi PostgreSQL 18 local đã đối chiếu đủ 11 bảng |
| Nhánh thử hết hạn | 20/12/2026 00:00 UTC; không dùng nhánh tạm làm database deploy lâu dài |

Flyway do Spring Boot 3.3.3 quản lý hiện cảnh báo PostgreSQL 18 mới hơn dải đã
được thư viện kiểm thử. Baseline/validate đã chạy thành công trên Neon 18.7 và
regression PostgreSQL 18 local; đây vẫn là giới hạn tương thích cần ghi nhận,
không che cảnh báo hay tự nâng cả Spring/Flyway trong lần triển khai này.

Regression tự động: `python3 scripts/test-legacy-adoption.py` với `PGHOST` local,
`PGPORT`, `PGUSER`, `PGPASSWORD` trỏ PostgreSQL dùng một lần. Script chỉ tạo/xóa
database UUID do chính nó tạo, từ chối host cloud. Bao gồm rollback check, nhầm
đích, thiếu backup, schema drift, orphan, dữ liệu nguyên vẹn và apply lặp lại.
Job container CI chạy regression này trước build/smoke production.
