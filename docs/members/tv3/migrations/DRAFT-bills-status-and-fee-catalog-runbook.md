# DRAFT — Vận hành migration hóa đơn TV3

INT-MIGRATION-02E · **PASS RUNTIME** trên clone 02E. Script vẫn là DRAFT và chỉ dùng cho MySQL 8.4 trên schema thử được TV5 phê duyệt.

## Cổng thực thi và phục hồi

1. **Khoanh vùng.** Ghi machine/endpoint, port, MySQL server UUID, tên schema, SHA của script và người duyệt vào manifest bên ngoài repo. Chỉ dùng `bluemoon_test` hoặc bản sao được duyệt có tên `bluemoon_test_<suffix>`. Từ chối `bluemoon_db`. Dùng tài khoản riêng với quyền đủ để đọc đầy đủ metadata và chỉ thao tác trên schema thử. Dừng backend, scheduler, job, kết nối ghi tay và đường ghi khác từ trước preflight đến hết postcheck. Named lock chỉ tuần tự hóa các phiên chạy script.
2. **Preflight chỉ đọc.** Ghép phần `SET` bên dưới và nội dung script thành một luồng SQL UTF-8 đưa qua stdin cho một phiên `mysql --batch --skip-reconnect --skip-force` với schema đã chọn. Kiểm tra exit code. Ở chế độ probe, chỉ chấp nhận exit khác 0 nếu log có `PREFLIGHT_OK` ngay trước lỗi `ABORT_GATE_BACKUP_RESTORE_OR_PROBE`. Bất kỳ lỗi nào trước đó đều chặn thực thi. Lưu số lượng dự kiến cập nhật và metadata baseline của đối tượng liên quan. Giữ stderr thô ở nơi hạn chế quyền vì lỗi MySQL có thể chứa giá trị. Chỉ chia sẻ marker, mã lỗi và số đếm đã lọc.
3. **Backup và rehearsal.** Dump toàn bộ cấu trúc và dữ liệu schema thử, gồm view, routine, trigger và event. Dùng một file riêng ngoài repo với quyền truy cập giới hạn. Ví dụ dùng `mysqldump --single-transaction --routines --triggers --events --hex-blob --set-gtid-purged=OFF --no-tablespaces --result-file=<file>` cùng endpoint, tài khoản được duyệt và schema nguồn. Dùng prompt mật khẩu hoặc credential store. Kiểm tra exit code, file có nội dung và SHA-256 bằng `Get-FileHash -Algorithm SHA256` hoặc `sha256sum`. Dùng chính file có hash đó để restore vào schema đích sạch, đã tồn tại và được duyệt trên môi trường cô lập. Kiểm tra statement có định danh schema/definer trước khi nạp để tránh ghi về nguồn. Đối chiếu cấu trúc, số dòng, tập ID và digest các giá trị được bảo toàn với baseline từng bảng. TV5 ký xác nhận kết quả và SHA trong manifest.
4. **Thực thi sau duyệt.** Xác nhận nguồn vẫn khớp baseline và writer vẫn dừng. Chạy lại cùng probe trong phiên mới, lần này cấp các giá trị attestation. Script chạy lại preflight trước khi qua cổng backup. Ghi nhận marker `ENVIRONMENT_OK`, `PREFLIGHT_OK`, `BACKUP_GATE_OK`, `BASELINE_SNAPSHOT_OK`, `EXPAND_OK`, `BACKFILL_OK`, `NORMALIZE_OK`, `CONSTRAINTS_OK` và `POSTCHECK_OK`, cùng exit code. Chỉ thành công khi có marker cuối và exit code 0.
5. **Dừng khi lỗi.** Đóng phiên, giữ writer tắt và lưu marker cuối, mã lỗi, metadata/số đếm thực tế đã lọc. MySQL DDL có implicit commit. Hai UPDATE có transaction riêng, chỉ được rollback khi transaction chưa commit. Khi DDL dở dang hoặc postcheck sai, không tự chạy lại hoặc tự hạ kiểu/drop constraint. TV5 quyết định sau khi đối chiếu baseline và phạm vi đã áp dụng. Ưu tiên restore backup đã xác minh trên schema sạch, cô lập, rồi đối soát trước khi bàn giao.

Biến đầu phiên probe (thay toàn bộ placeholder bằng thông tin đã được duyệt):

```sql
SET @bm02c_approved_schema = '<schema thử được TV5 duyệt>';
SET @bm02c_approved_server_uuid = '<UUID server trong manifest>';
SET @bm02c_writers_stopped = 1;
SET @bm02c_execute = 0;
```

Chỉ khi bước 3 và 4 được xác nhận mới dùng `@bm02c_execute = 1`, đặt `@bm02c_backup_sha256` và `@bm02c_rehearsed_backup_sha256` bằng SHA-256 chữ thường của cùng file, rồi đặt `@bm02c_rehearsal_verified = 1` và `@bm02c_baseline_verified = 1`. Các biến là xác nhận từ manifest đã được TV5 duyệt. SQL không đọc hoặc tự xác thực file backup.

## Tương thích và phạm vi

| Trường hợp | Kết quả theo thiết kế |
|---|---|
| SC01–SC03 | Tạo bảng danh mục còn thiếu, thêm snapshot còn thiếu dạng nullable, chuyển ENUM/VARCHAR đã đối soát. Campaign đã có dòng mà thiếu danh mục phù hợp phải dừng. |
| SC04, SC07 | Chỉ tiếp tục với các cột và constraint nhận diện được, dữ liệu qua lại toàn bộ preflight và TV5 đã duyệt trạng thái thực tế. |
| SC05–SC06 | Bỏ qua DDL đã đạt cấu trúc và UPDATE có số dự kiến bằng 0. FK `NO ACTION` hiện hữu được giữ khi đồng nhất với RESTRICT tức thời trên InnoDB. FK mới khai báo RESTRICT cả hai chiều. |
| SC08–SC11 | Dừng trước DDL nếu duplicate, orphan, mapping sai, schema không tương thích, thiếu `bills` hoặc sai server/schema. Giữ `idx_bill_household_id` vì chưa chứng minh có thể gỡ an toàn. |

## MT01–MT18 — Đặc tả kiểm chứng cho INT-MIGRATION-02D

Dùng fixture giả và bản sao riêng cho từng ca. Với ca bị chặn, đối chiếu metadata và digest trước/sau để xác nhận không phát sinh thay đổi ngoài phạm vi mong đợi. Với ca thực thi thành công, lưu exit code, marker và số đếm, không lưu dòng dữ liệu nghiệp vụ.

| Ca | Fixture | Kỳ vọng và cách xác minh |
|---|---|---|
| MT01 | Server UUID sai trên schema cô lập. Lần khác dùng schema giả có tên ngoài allowlist. | `ABORT_PRE01_TARGET`, không có marker preflight. Không thử bằng schema dev thật. |
| MT02 | Bills ENUM cũ, đủ danh mục và một campaign mapping duy nhất. | Đủ marker, status đạt kiểu/mapping, số UPDATE bằng dự kiến. Đối soát theo ID. |
| MT03 | Chỉ có bảng bills và snapshot còn thiếu, không có ba bảng phí. | Tạo đủ bảng/khóa/index. Các cột snapshot mới của bill đã có đều NULL. |
| MT04 | Schema Hibernate cập nhật một phần, gồm cột/chỉ mục tương thích đã có. | Bỏ qua đối tượng tương đương, chỉ thêm phần thiếu. Đối chiếu metadata và log phase. |
| MT05 | Status NULL, giá trị ngoài tập hoặc sai chữ hoa ở từng bảng status. | `ABORT_PRE05_*` trước DDL. |
| MT06 | Lần lượt cấu hình duplicate trên U01–U06 khi thiếu unique. Thêm bộ control có ít nhất một thành phần NULL với key nullable. | Duplicate đầy đủ bị chặn ở PRE-07. Các nhóm có NULL vẫn hợp lệ; xác minh theo collation thật. |
| MT07 | Campaign NULL FK có mã không tồn tại trong danh mục, hoặc danh mục còn thiếu. | `ABORT_PRE09_*`, không tự tạo dòng FeeType. |
| MT08 | Hai FeeType cùng mã theo so sánh không phân biệt hoa thường, nhưng khác nhau dưới collation unique nguồn. | PRE-09 báo mapping mơ hồ và không chọn ID. |
| MT09 | Sai bảng/cột FK, FK composite, CASCADE hoặc tên FK mục tiêu bị chiếm. | `ABORT_PRE08_FK_CONFLICT`, metadata FK giữ nguyên. |
| MT10 | Hai campaign bắt buộc OPEN có key dự kiến trùng dưới collation đích; ca phụ có key đích chiếm bởi key cũ của dòng khác. | PRE-10 báo trùng dự kiến hoặc xung đột trung gian trước cập nhật. |
| MT11 | Chạy lần hai trên bản sao đã đạt toàn bộ mục tiêu, với manifest mới đã duyệt. | Marker cuối, cả hai số UPDATE bằng 0, không có DDL đích phát sinh và metadata/digest không đổi. |
| MT12 | Bản sao thử cho phép expand nhưng chủ động gây lỗi ở một DDL sau đó. | Batch trả lỗi, thiếu marker cuối. Kiểm kê phần đã commit và diễn tập quyết định phục hồi theo runbook. |
| MT13 | Backup đầy đủ đã băm, restore sang schema thử sạch được duyệt. | Exit code 0, cùng SHA file, metadata/số dòng/ID/digest khớp baseline trước duyệt. |
| MT14 | Probe DML trên bản sao với status hợp lệ, sai case, sai enum và NULL trên cả ba bảng. | Chỉ status hợp lệ được nhận. Kiểm tra lỗi CHECK/NOT NULL và rollback fixture riêng. |
| MT15 | Probe đủ U01–U06, gồm cặp nullable hợp lệ và chuỗi trùng theo collation. | MySQL từ chối khóa trùng đầy đủ. NULL theo đúng semantics của unique. |
| MT16 | Probe orphan FK, cập nhật/xóa FeeType đang có campaign và campaign có FK NULL nếu schema cho phép. | Orphan và thay đổi cha bị từ chối bằng FK. Nullable vẫn theo mapping. |
| MT17 | Bills giả có cùng tổng tiền nhưng khác tiền từng ID, ngày, snapshot hoặc tham chiếu; gồm snapshot NULL. | Migration chuẩn giữ từng giá trị và tập ID. So sánh snapshot riêng theo ID, không dùng tổng tiền. |
| MT18 | Bản sao script kiểm thử chèn một thay đổi giả giữa snapshot và postcheck. Chạy riêng các biến thể đổi số tiền theo ID, index mục tiêu hoặc metadata bảng ngoài phạm vi. | Postcheck trả lỗi `ABORT_POST*`, không có `POSTCHECK_OK`, sau đó phục hồi bản sao theo runbook. |

Khi nghiệm thu 02D, ưu tiên xác minh rendering CHECK từ MySQL 8.4, việc đọc metadata theo quyền thật, các collation đích, và cơ chế abort của `PREPARE` từ CLI batch. Xác minh toàn bộ ma trận trên bản sao trước mọi lần triển khai khác.

## INT-MIGRATION-02E — Kết quả trên clone cô lập

- **D-R07.** Trên MySQL 8.4.13 với session `latin1`, probe dùng `DATABASE()` cũ tái hiện lỗi `1267`. Bản `utf8mb3_tolower_ci` đạt `PREFLIGHT_OK` rồi dừng ở cổng probe như thiết kế.
- **D-R08.** Clone dở dang đã có cả ba cột `VARCHAR NOT NULL` và CHECK enforced. MySQL trả dấu nháy delimiter dưới dạng hai byte `5C27` trong `CHECK_CLAUSE`, làm cả ba signature trả `0`. Chuẩn hóa cặp byte đó trước khi so chữ ký chính xác. Sau sửa cả ba probe trả `1`. MT14 xác minh giá trị sai, sai hoa thường và `NULL` vẫn bị từ chối, cùng biểu thức yếu thêm `OR 1 = 1` bị chặn ở preflight.
- **D-R03, D-R04 và D-R06.** POST-15 kiểm tra cả metadata cần giữ bên trong bốn bảng mục tiêu. U03 kiểm tra collation xử lý 26 cặp chữ ASCII hoa/thường. Cổng backup ép charset của SHA đầu vào để phiên probe thiếu hash dừng bằng assertion dự kiến, thay vì lỗi regex `3995`.
- **Recovery và 02E.2.** Backup gốc 161.061 byte, SHA-256 `46b0ceaba006449ebf33e0c8d118a08f7a6076820209bf28d26c75bc981bac89`. Sau restore có 19 bảng, sai khác metadata và digest dữ liệu so với `bluemoon_test` bằng 0. First migration exit `0`, đủ 9 marker, backfill `0/0`. Giữ 149 hóa đơn gồm 128 `UNPAID`, 21 `PAID`, và FK `payment_transactions.bill_id → bills.id`.
- **02E.3.** Backup sau migration 163.423 byte, SHA-256 `cc43153f189cc9b5c3b0f8681880649480c02e8b008ea1840dadd1075f9e1373`. Restore rehearsal trên clone cho metadata và digest giống nhau. Rerun exit `0`, đủ 9 marker, backfill `0/0`, `Com_alter_table=0`, `Com_create_index=0`. Ba lần tạo bảng là bảng tạm của phiên.
- **02E.4.** MT01–MT18 đạt **18/18 PASS RUNTIME**. MT02 kiểm thử ba ENUM cũ với 3 cập nhật mapping và 3 cập nhật key. MT06/MT15 bao phủ U01–U06 và trường hợp `NULL`. MT08/MT10 bao phủ mapping mơ hồ, mapping sai, trùng key dự kiến và xung đột trung gian. MT12 tái hiện lỗi DDL sau `EXPAND_OK` rồi phục hồi. MT18 phát hiện sai số tiền từng ID dù tổng giữ nguyên, thiếu index và thay đổi metadata cả trong lẫn ngoài bảng mục tiêu. Bốn ca được chạy lại sau khi sửa bộ sinh fixture chấp nhận dấu hai chấm trong key giả.
- **Sau dọn fixture.** Clone khớp backup sau migration. Đối soát chỉ đọc cho thấy metadata và digest nguồn giữ nguyên. Giữ hai bản backup và áp dụng bằng chứng trong phạm vi clone đã kiểm tra.

## INT-MIGRATION-02F — Phạm vi nghiệm thu

TV5 đã review tĩnh độc lập script SQL, runbook và nhật ký. Codex thực thi và bàn giao bằng chứng PASS RUNTIME của INT-MIGRATION-02E trên MySQL 8.4.13, schema thử `bluemoon_test_migration_02e`.

TV5 duyệt **commit và push** ba file của gói lên `feature/tv3-billing`. Migration vẫn **DRAFT** cho triển khai database thực tế. Việc chạy migration trên môi trường khác cần phê duyệt riêng cho server/schema và bằng chứng backup/restore tương ứng. 02F không chạy lại migration.
