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
