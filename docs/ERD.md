# ERD BlueMoon — DRAFT

**Trạng thái DRAFT.** TV2 chủ trì, TV5 phối hợp tài liệu. TV1 duyệt liên kết tài khoản, TV3 duyệt liên kết hóa đơn và TV4 duyệt dữ liệu thanh toán. Phần dưới mô tả ánh xạ JPA quan sát qua NHIỆM VỤ 01. Chưa xác minh schema trong MySQL đang chạy.

## Mô hình hiện thấy trong mã

| Lớp/tập dữ liệu | Khóa hoặc định danh thấy trong mã | Quan hệ và lưu ý |
|---|---|---|
| `User` / `users` | `id`, `residentId` | `residentId` kiểu `Long` trỏ tới cư dân về mặt logic. Chưa xác minh khóa ngoại hoặc quan hệ 1–1 ở DB |
| `Resident` / `residents` | `id`, `apartmentNumbers` | `apartmentNumbers` lưu qua `resident_apartment_numbers`, khóa hàng phía cư dân là `resident_id` |
| `Apartment` / `apartments` | `id`, `apartmentNumber` duy nhất theo annotation | `residentIds` và `billIds` lưu qua `apartment_residents` và `apartment_bills` |
| `Bill` / `bills` | `id`, `apartmentNumber` | Lưu số căn hộ, loại khoản, tiền, hạn, trạng thái, mã tham chiếu, URL QR và trường liên quan giao dịch |
| `ApartmentFeeUnit` / `apartment_fee_units` | `id` | Bộ đơn giá được service đọc khi tính một số khoản phí |
| `Notification`, `ManualNotification` | ID bản ghi và dữ liệu người nhận | Thông báo từng cư dân và bản ghi đợt gửi tay. Kiểm tra quan hệ người nhận khi chốt sơ đồ |

## Thanh toán — quy ước đã thống nhất Giai đoạn 2

Phần thanh toán dưới đây được TV4 đề xuất theo quy ước nhóm cung cấp ngày 2026-12-07. Tiêu đề ERD tổng thể vẫn là **DRAFT** vì các phần user–resident, hộ gia đình, khoản thu và migration chưa được chốt.

| Bảng | Cột | Kiểu đề xuất | Quy tắc |
|---|---|---|---|
| `payment_transactions` | `id` | `BIGINT` identity | Khóa chính |
|  | `bill_id` | `BIGINT` not null | FK tới `bills.id` |
|  | `provider` | `VARCHAR` / enum | `SEPAY` hoặc `CASH` |
|  | `provider_transaction_id` | `VARCHAR` nullable cho CASH | ID giao dịch bên cung cấp; unique cùng `provider` |
|  | `amount` | `BIGINT` | VND nguyên, Java `Long`; `Bill.amount` hiện còn là `Double`, cần TV3 xác nhận/chuyển đổi |
|  | `status` | `VARCHAR` / enum | `PENDING`, `SUCCESS`, `FAILED` |
|  | `transaction_time` | `LocalDateTime` / `DATETIME` | Chốt múi giờ khi triển khai |
|  | `created_at` | `LocalDateTime` / `DATETIME` | Thời điểm ghi nhận nội bộ |

Ràng buộc chống trùng: `UNIQUE(provider, provider_transaction_id)`. Webhook lặp phải được nhận diện trong transaction và không cập nhật bill hoặc gửi thông báo lần hai. Bảng giao dịch liên kết tới Bill; không thay thế `Bill.paymentReferenceCode` hiện tại (TV3 tạo `RF` + bill ID + timestamp). Dữ liệu cư trú hiện không lưu lịch sử chủ hộ, vì vậy quy tắc cho chủ hộ cũ cần mô hình dữ liệu lịch sử từ TV2 trước khi triển khai đầy đủ.

Kiểm tra entity hiện có cho thấy `Resident` chỉ có tập `apartmentNumbers` và role `ADMIN`/`RESIDENT`; chưa có cờ chủ hộ, thành viên hộ hoặc lịch sử cư trú. Do đó không thể phân quyền chính xác theo chủ hộ hiện tại/cũ chỉ từ schema hiện có. Cần TV2 bổ sung/duyệt mô hình này trước khi bật các API cư dân; không được suy quyền từ số căn hộ do client gửi.

Thống kê đã chốt theo công thức: tổng phải thu là tổng bill hợp lệ, bỏ bill hủy; đã thu là tổng giao dịch `SUCCESS` của `CASH` và `SEPAY`; còn phải thu bằng tổng phải thu trừ đã thu; tỷ lệ thu bằng đã thu / tổng phải thu × 100%. Cần phân biệt kỳ hóa đơn với thời điểm dòng tiền. Hiện `BillStatus` chưa có trạng thái hủy, nên phần nhận diện bill hợp lệ còn chờ TV3.

```mermaid
flowchart LR
    U["User"] -->|"residentId tới Resident.id"| R["Resident"]
    R -->|"apartmentNumbers qua resident_apartment_numbers"| A["Apartment"]
    A -->|"residentIds qua apartment_residents"| R
    A -->|"billIds qua apartment_bills"| B["Bill"]
    B -->|"apartmentNumber"| A
    FU["ApartmentFeeUnit"] -.->|"đơn giá dùng khi tạo bill"| B
    N["Notification và ManualNotification"] -->|"người nhận"| R
```

Mũi tên biểu diễn dữ liệu được tham chiếu hoặc sử dụng trong mã. Cardinality, nguồn dữ liệu chuẩn và ràng buộc DB chờ nhóm xác minh. Overload tự đăng ký và thêm tài khoản thủ công cập nhật phía căn hộ khác nhau. Nhánh xóa hóa đơn cũng có hành vi dọn liên kết khác nhau.

## Điểm chưa chốt

| Điểm cần quyết định | Thành viên duyệt |
|---|---|
| Cardinality User–Resident, role tài khoản và chính sách hồ sơ khi vô hiệu/xóa | TV1, TV2 |
| Khóa căn hộ chuẩn và cách cập nhật hai phía. Mô hình hộ, chủ hộ, thành viên hộ, biến động và thời hạn cư trú | TV2, TV1, TV3 |
| Mô hình loại khoản thu, đợt/kỳ, đóng góp, đích hộ/căn hộ, liên kết bill và khóa chống tạo trùng | TV3, TV2, TV4 |
| Bảng giao dịch và mối quan hệ với hóa đơn, định danh nhà cung cấp, ràng buộc chống trùng, thời gian giao dịch và dữ liệu thống kê | TV4, TV3, TV2 |
| FK, index, quy tắc xóa/cascade, dữ liệu cũ và chiến lược migration nếu cần | TV2, TV1, TV3, TV4, TV5 |
| Kiểu tiền, ngày/giờ, trạng thái cư trú, trạng thái bill và giao dịch | TV2, TV3, TV4, TV5 |

Điểm chốt được cập nhật cùng [API contract](API_CONTRACT.md) và nhật ký PR tương ứng. Sơ đồ dùng tên trường và ví dụ giả khi cần.
