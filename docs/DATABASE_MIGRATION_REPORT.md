# BlueMoon — Báo cáo khảo sát migration database

- Mã nhiệm vụ: INT-MIGRATION-01A–F
- Chủ trì: TV5
- Ngày khảo sát: 08/12/2026
- Mốc mã nguồn đối chiếu: `edc458c` trên `main` (PR #6)
- Trạng thái: **PASS WITH FINDINGS — Assessment only**

## 1. Mục tiêu và phạm vi

Kiểm kê schema MySQL local, đối chiếu với mô hình JPA và ERD, phát hiện khoảng cách về cấu trúc và toàn vẹn dữ liệu, đề xuất kế hoạch migration. Chỉ thực hiện truy vấn đọc metadata và số đếm tổng hợp; không thay đổi schema, dữ liệu, mã nghiệp vụ hoặc chạy lại ứng dụng. Không xuất thông tin cá nhân hay thông tin xác thực.

Nguồn đối chiếu: `docs/ERD.md`, `docs/API_CONTRACT.md`, `docs/TEST_PLAN.md`, `docs/TASK_LOG.md`, mã Java tại `edc458c` và kết quả SQL do TV5 cung cấp. Các module chưa merge không thuộc schema mục tiêu đã xác minh.

## 2. Kiểm kê schema (01A)

| Chỉ tiêu | bluemoon_db | bluemoon_test |
|---|---:|---:|
| Số bảng | 11 | 15 |
| Engine | InnoDB | InnoDB |
| Căn hộ | 50 | 66 (ước tính) |
| Cư dân | 1 | 25 (ước tính) |
| Tài khoản | 1 | 13 (ước tính) |
| Hóa đơn | 0 | 8 |
| Hộ gia đình | Chưa có bảng | 13 (ước tính) |
| Thành viên hộ | Chưa có bảng | 16 (ước tính) |
| Lịch sử đại diện | Chưa có bảng | 14 (ước tính) |
| Yêu cầu đổi đại diện | Chưa có bảng | 3 (ước tính) |

Số liệu ban đầu lấy từ `information_schema.TABLES.TABLE_ROWS`, chỉ là ước tính đối với InnoDB. Số căn hộ, cư dân, tài khoản và hóa đơn của dev đã được xác nhận bằng COUNT(*); số hóa đơn test được xác nhận qua thống kê theo trạng thái. Hai bảng `apartment_residents` và `resident_apartment_numbers` của dev đều có 0 bản ghi theo COUNT(*).

Hai schema lịch sử `bluemoon_int02a1_30e29117` và `bluemoon_int02b_040b8a7e` vẫn tồn tại; chưa khảo sát nội dung, không xóa. Phiên bản MySQL runtime chưa được ghi nhận trong kết quả SQL của lượt khảo sát này.

Thư mục entity có 12 lớp Java, gồm 11 JPA Entity và `ChangePasswordRequest` là lớp dữ liệu yêu cầu không có @Entity. Chưa thấy tệp migration Flyway/Liquibase trong cây mã nguồn đã kiểm kê. `PaymentTransaction` chưa có trên main tại mốc khảo sát.

## 3. Cấu trúc cột (01B)

Schema test có 92 cột. Truy vấn so sánh từ test sang dev ghi nhận 29 cột thiếu ở dev:

| Bảng | Số cột | Nội dung |
|---|---:|---|
| bills | 2 | household_id, representative_resident_id_at_issue; nullable |
| household_head_change_requests | 7 | Bảng mới |
| household_members | 9 | Bảng mới |
| household_representative_history | 6 | Bảng mới |
| households | 4 | Bảng mới |
| users | 1 | resident_access_restricted, BIT(1) NOT NULL |
| Tổng | 29 | |

Không ghi nhận khác biệt kiểu dữ liệu hoặc nullable của các cột cùng tên trong chiều so sánh đã chạy. Chưa kiểm tra chiều dev sang test, giá trị mặc định, collation, CHECK hoặc toàn bộ thuộc tính của từng Entity. `LocalDate` của hộ/thành viên được lưu DATE; khoảng đại diện dùng DATETIME(6), phù hợp khai báo JPA đã đối chiếu. `Bill.amount` là Double/double; `User.dateCreated` là String/varchar(255).

## 4. Khóa và index (01C)

Schema test có 30 ràng buộc: 11 PK, 15 FK, 4 UNIQUE; có 28 index. Toàn bộ 15 FK ghi nhận UPDATE_RULE và DELETE_RULE là NO ACTION. Không suy ra hành vi cascade ở tầng JPA hoặc service từ thông tin này.

UNIQUE đã có: apartments.apartment_number, residents.email, household_members.previous_membership_id, household_representative_history.head_change_request_id. Lịch sử đại diện có index (household_id, effective_from, effective_to).

| Quan hệ logic chưa có FK | Nguyên nhân trong JPA đã đối chiếu |
|---|---|
| users.resident_id → residents.id | Long |
| bills.household_id → households.id | Long |
| bills.representative_resident_id_at_issue → residents.id | Long |
| apartment_bills.bill_id → bills.id | ElementCollection giá trị Long |
| apartment_residents.resident_id → residents.id | ElementCollection giá trị Long |

Bốn bảng liên kết `apartment_bills`, `apartment_residents`, `resident_apartment_numbers`, `manual_notification_residents` chưa có PK hoặc UNIQUE trong kết quả khảo sát. `users` và `bills` chỉ có index PRIMARY. Chưa thấy ràng buộc DB trực tiếp đảm bảo không chồng lấn thời gian hoặc tối đa một yêu cầu PENDING mỗi hộ; cần kiểm chứng cơ chế service và khóa giao dịch riêng.

## 5. Kiểm tra dữ liệu (01D)

Tất cả phép kiểm D01–D16 dưới đây áp dụng cho **bluemoon_test**, không phải database phát triển hoặc môi trường sản xuất.

| Mã | Điều kiện kiểm tra | Số đếm | Đánh giá |
|---|---|---:|---|
| D01 | User có resident_id không tồn tại | 0 | PASS |
| D02 | Bill có household_id không tồn tại | 0 | PASS |
| D03 | Bill có representative ID không tồn tại | 0 | PASS |
| D04 | Bill thiếu household_id | 4 | REVIEW |
| D05 | Bill thiếu representative ID | 5 | REVIEW |
| D06 | end_date hộ nhỏ hơn start_date | 0 | PASS |
| D07 | end_date thành viên nhỏ hơn start_date | 0 | PASS |
| D08 | effective_to không lớn hơn effective_from | 0 | PASS |
| D09 | Nhóm resident_id có nhiều tài khoản | 0 | PASS |
| D10 | apartment_bills có bill_id không tồn tại | 0 | PASS |
| D11 | apartment_residents có resident_id không tồn tại | 0 | PASS |
| D12 | Cặp hộ cùng căn hộ chồng lấn ngày (hai đầu inclusive) | 0 | PASS |
| D13 | Cặp lần cư trú cùng cư dân chồng lấn ngày | 0 | PASS |
| D14 | Cặp nhiệm kỳ đại diện cùng hộ chồng lấn [from,to) | 0 | PASS |
| D15 | Nhóm hộ có nhiều yêu cầu PENDING | 0 | PASS |
| D16 | Khoảng ngày thành viên nằm ngoài khoảng ngày hộ | 0 | PASS |

Tổng hợp: 14/16 PASS, 2/16 REVIEW, 0 FAIL theo tiêu chí khảo sát. PASS chỉ có nghĩa không tìm thấy vi phạm theo truy vấn và dữ liệu tại thời điểm kiểm tra; không chứng minh toàn bộ quy tắc nghiệp vụ hoặc an toàn khi thao tác đồng thời. D01–D03, D10–D11 loại trừ giá trị NULL; D12–D14 đếm cặp, D09/D15 đếm nhóm.

### Hóa đơn thiếu snapshot

| Trạng thái | Tổng | Thiếu hộ | Thiếu đại diện | Thiếu cả hai | Đủ cả hai |
|---|---:|---:|---:|---:|---:|
| UNPAID | 4 | 2 | 2 | 2 | 2 |
| PAID | 4 | 2 | 3 | 2 | 1 |
| Tổng | 8 | 4 | 5 | 4 | 3 |

Có 5 hóa đơn riêng biệt thiếu ít nhất một snapshot (4 thiếu cả hai, 1 chỉ thiếu đại diện). Trong đó 2 hóa đơn UNPAID. Đây là dữ liệu test tồn lưu, có thể bao gồm fixture legacy; chưa đối chiếu nguồn gốc từng bản ghi. Không tự sửa hoặc gán snapshot. Dev có 0 hóa đơn và không có bản ghi trong hai bảng liên kết cư trú đã đếm, nên chưa thấy nhu cầu backfill hóa đơn ở bản dev local hiện tại. Không suy rộng sang database của thành viên khác.

## 6. Danh mục phát hiện

| ID | Phát hiện | Hướng xử lý đề xuất |
|---|---|---|
| MIG-01 | Dev thiếu bốn bảng hộ/lịch sử | Kiểm thử migration trên bản sao |
| MIG-02 | Mô hình liên kết legacy và hộ mới cùng tồn tại | Xác định nguồn dữ liệu chuẩn, rà consumer trước khi loại bỏ |
| MIG-03 | Cần xác minh khóa/index bảng mới | Đã khảo sát 01C; xem MIG-13–20 |
| MIG-04 | Chưa thấy hệ migration có phiên bản | Đánh giá Flyway sau khi schema ổn định |
| MIG-05 | Hai schema thử lịch sử còn tồn tại | Giữ nguyên; rà nhu cầu tại INT-10 |
| MIG-06 | Các bảng khảo sát đều InnoDB | Ghi nhận, không cần thay đổi |
| MIG-07 | Số tiền dùng double | TV3/TV4 xác nhận quy tắc làm tròn, đánh giá DECIMAL/BigDecimal hoặc số nguyên VND |
| MIG-08 | Snapshot hóa đơn nullable, 5 hóa đơn test thiếu snapshot | Đối soát theo BD-04, giữ ngoại lệ legacy |
| MIG-09 | Dev thiếu resident_access_restricted NOT NULL | Xác nhận giá trị khởi tạo và bảo toàn quyền tài khoản |
| MIG-10 | users.resident_id thiếu index | Đã xác nhận 01C; đánh giá cùng MIG-13/17 |
| MIG-11 | users.date_created là varchar | Rà định dạng và chuyển đổi có kiểm chứng nếu cần |
| MIG-12 | Chưa có households.occupancy_type trên main | Chờ module TV2, không tự suy diễn dữ liệu legacy |
| MIG-13 | User–Resident thiếu FK | Xác nhận vòng đời tài khoản/cư dân trước khi thêm |
| MIG-14 | Hai snapshot Bill thiếu FK | Xác nhận quy tắc lưu lịch sử và xóa dữ liệu trước khi thêm |
| MIG-15 | Hai bảng liên kết căn hộ thiếu FK phía Bill/Resident | Rà consumer legacy trước khi quyết định |
| MIG-16 | Bốn bảng liên kết không có PK/UNIQUE | Kiểm kê NULL/trùng cặp và semantics trước khi siết |
| MIG-17 | Chưa có UNIQUE trên users.resident_id | Xác nhận cardinality với TV1/TV2 |
| MIG-18 | Bills chỉ có PRIMARY index | Đánh giá index theo truy vấn thực tế và EXPLAIN |
| MIG-19 | Chưa thấy ràng buộc DB chống chồng lấn | Rà service locking, transaction, test đồng thời |
| MIG-20 | 15 FK đều NO ACTION | Giữ nguyên cho đến khi xác minh hành vi xóa toàn hệ thống |

MIG-03 và MIG-10 là các finding kiểm kê đã được làm rõ, không phải lỗi độc lập cần sửa thêm. Danh mục không tương đương 20 lỗi đã tái hiện.

## 7. Phương án migration đề xuất (01E)

Áp dụng Expand–Migrate–Validate–Contract. Chưa phê duyệt thực thi hoặc tạo script DDL trong nhiệm vụ này.

1. **Chuẩn bị:** chốt schema mục tiêu theo các PR đã duyệt; kiểm tra phiên bản MySQL, cấu hình, kích thước và nguồn dữ liệu; sao lưu có kiểm soát quyền và thử khôi phục trên môi trường cô lập. Không commit dump chứa dữ liệu hoặc bí mật.
2. **Expand:** bổ sung bảng/cột/index cần thiết theo thứ tự phụ thuộc. Giữ nguyên bảng và liên kết cũ. Xác nhận giá trị khởi tạo của cột quyền NOT NULL trước khi áp dụng lên dữ liệu hiện có.
3. **Migrate:** chỉ backfill khi có bằng chứng xác định hộ và đại diện đúng thời kỳ; giữ Bill.id, snapshot số căn và tham chiếu giao dịch. Ghi riêng bản ghi không xác định được. Không mặc định occupancy_type, không chuyển hóa đơn cũ sang hộ mới, không thay đổi số tiền hoặc trạng thái thanh toán tùy tiện.
4. **Validate:** chạy migration trên schema bản sao bằng tài khoản giới hạn phù hợp, so sánh số bản ghi/định danh, xác minh D01–D16 và các quy tắc bổ sung, kiểm tra quyền, rollback/restore và hồi quy liên module. Chưa chạy bước này trong nhiệm vụ khảo sát.
5. **Contract:** chỉ bổ sung ràng buộc nghiêm ngặt hoặc loại bỏ liên kết cũ khi dữ liệu đã đối soát, tất cả consumer đã chuyển và owner đã duyệt. Không ép NOT NULL cho snapshot legacy khi còn trường hợp chưa xác định. Với MySQL DDL có implicit commit, không giả định rollback transaction đủ để phục hồi toàn bộ thay đổi schema.

Đề xuất Flyway để quản lý schema có phiên bản sau khi thiết kế TV2–TV4 ổn định. Cần xác định baseline riêng cho database đã tồn tại và kiểm chứng cài đặt mới từ schema rỗng. Hiện main sử dụng `spring.jpa.hibernate.ddl-auto=update`; chỉ chuyển sang `validate` sau khi migration đầy đủ được kiểm chứng. Không khởi động backend trên dev chỉ để kiểm kê vì có thể tự cập nhật schema.

## 8. Điều kiện triển khai và nghiệm thu migration thực tế

- TV1 xác nhận quyền, cardinality User–Resident và giá trị khởi tạo quyền giới hạn.
- TV2 xác nhận ERD vật lý, ngày hiệu lực, occupancy_type và chuyển đổi liên kết cư trú.
- TV3 xác nhận kiểu tiền, kỳ/đợt, khóa chống trùng và snapshot hóa đơn.
- TV4 xác nhận liên kết giao dịch, đối soát và lưu lịch sử thanh toán.
- TV5 đối chiếu đầy đủ JPA/schema, kiểm tra chênh lệch hai chiều, defaults, ràng buộc, dữ liệu dev/legacy và kiểm thử trên bản sao; nhóm duyệt schema/script trước khi áp dụng.
- Xác minh backup/restore, cài đặt mới, nâng cấp dữ liệu hiện có và tính lặp lại của quy trình; không làm mất định danh, dữ liệu lịch sử hoặc mở rộng quyền trái nghiệp vụ.
- Chạy regression (mốc trước đó 27/27 PASS), fail-fast và test nghiệp vụ/đồng thời tương ứng trên schema mục tiêu. Không sử dụng kết quả test cũ làm bằng chứng migration mới đã đạt.

## 9. Kết luận (01F)

Hoàn thành khảo sát read-only và đề xuất migration, đủ căn cứ lập tài liệu điều phối. Chưa triển khai migration, chưa thay đổi DB, chưa chạy lại Maven, chưa kiểm chứng trên máy thành viên khác và chưa chốt toàn bộ schema vật lý. Không dùng thêm Codex trong lượt khảo sát. Chờ review tài liệu, commit/push và phê duyệt riêng cho công việc triển khai migration.

## 10. Bổ sung đối soát chỉ đọc TV2-S03A

TV5 cung cấp kết quả đối soát trên database phát triển local `bluemoon_db` dùng MySQL `8.4.13`. Lượt đối soát chỉ đọc và giữ nguyên dữ liệu, schema.

| Phép kiểm | Kết quả |
|---|---|
| L01–L07 · Đối soát liên kết legacy | Cả bảy phép kiểm đều trả `0` |
| L08 · Tài khoản chưa liên kết cư dân | `0` |
| L09 · Tham chiếu cư dân mồ côi từ tài khoản | `0` |
| L10 · Cư dân chưa có tài khoản | `0` |
| Trạng thái căn hộ | `VACANT = 50` |

Các bảng quan hệ legacy hiện có trong tập dữ liệu local này không chứa liên kết cần backfill. Kết quả giới hạn ở dữ liệu `bluemoon_db` đã khảo sát. Mức sẵn sàng cho môi trường sản xuất vẫn chờ đối soát dữ liệu đích, kiểm chứng backfill trên bản sao có dữ liệu đại diện và nghiệm thu migration. Lượt đối soát chưa chạy migration.
