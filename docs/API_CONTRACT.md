# API contract BlueMoon — DRAFT

**Trạng thái DRAFT.** TV5 điều phối. TV1–4 và các bên gọi API duyệt theo module. Bảng dưới đây ghi mapping và lời gọi thấy trong NHIỆM VỤ 01. Từng method, tham số, payload, status, quyền và hành vi cần được xác minh trước khi dùng làm contract triển khai.

## API hiện thấy trong mã

| Module / chủ trì | Method và đường dẫn | Quan sát từ báo cáo |
|---|---|---|
| Auth / TV1 | `POST /api/auth/login` | `AuthController` xác thực và trả JWT. UI lưu token và chọn route |
| Đăng ký / TV1 | `POST /api/auth/register`, `GET /api/auth/send-otp`, `POST /api/auth/resend-otp`, `POST /api/auth/verify-otp` | Dữ liệu tạm giữ trong session. UI đăng ký gọi gửi lại và xác minh. Chưa thấy route hiện hành gọi GET gửi OTP |
| Mật khẩu / TV1 | `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`, `GET/POST /api/user/change-password` | Nhánh OTP đặt lại và nhánh đổi mật khẩu trong hồ sơ. Rà ràng buộc với tài khoản hiện tại |
| Hồ sơ / TV1 | `GET /api/user/home` | Dựa trên danh tính request, trả thông tin tài khoản và `resident`. Hồ sơ và payment dùng để đọc căn hộ |
| Quản trị user / TV1, TV2 | `GET /api/admin/users`, `POST /api/admin/users/add`, `GET/POST /api/admin/users/edit/{id}`, `GET /api/admin/users/resident-info/{userId}`, `POST /api/admin/users/activate/{id}`, `POST /api/admin/users/deactivate/{id}`, `POST /api/admin/users/delete/{id}`, `POST /api/admin/users/batch/activate`, `POST /api/admin/users/batch/delete` | Đường quản trị tài khoản và cư dân. Kiểm tra thống nhất `id`, `userId` và `residentId` |
| Căn hộ / TV2 | `GET /api/apartments/list`, `GET /api/apartments/filter`, `GET /api/apartments/floors`, `POST /api/apartments/batch-update-status` | Danh sách, lọc, tầng, trạng thái. Rà yêu cầu quyền admin cho thao tác ghi |
| CRUD căn hộ / TV2 | `GET /api/admin/apartment-list`, `POST /api/admin/apartment-list/add-apartment`, `POST /api/admin/apartment-list/edit-apartment`, `GET /api/admin/apartment-list/edit-apartment/{id}`, `GET /api/admin/apartment-list/residents/{apartmentId}`, `DELETE /api/admin/apartment-list/delete/{id}` | API quản lý căn hộ và lấy dữ liệu cư dân theo ID căn hộ |
| Hồ sơ căn hộ / TV2 | `GET /api/user/apartment-detail?apartmentNumber={apartmentNumber}` | Hiện trả `apartment`, `residents`, `bills`. Cần xác minh quyền sở hữu với TV1; hồ sơ và payment dùng chung |
| Lọc cư dân / TV2 | `GET /api/residents/filter`, `GET /api/residents/admin/filter` | Bảng admin dùng nhánh admin. Cần kiểm tra quyền vì prefix khác `/api/admin/` |
| Hóa đơn / TV3 | `GET/POST /api/admin/bills`, `GET/DELETE /api/admin/bills/{id}`, `PUT /api/admin/bills/edit/{id}`, `GET /api/bills/filter` | Danh sách, tạo, sửa, xóa và lọc. Soát nhất quán liên kết căn hộ và dữ liệu tiền/hạn |
| Hóa đơn, mapping khác / TV3, TV4 | `GET /api/bills/list`, `GET/DELETE /api/bills/{id}`, `POST /api/bills/{id}/mark-paid` | Có mapping, chưa thấy consumer ở route React hiện hành theo báo cáo. Thống nhất với API quản trị trước khi gắn consumer |
| Xác nhận tay / TV3, TV4 | `POST /api/admin/bills/{id}/confirm-payment` | `AdminBillController` gọi `BillService`. Có nhánh ghi nhận thủ công, chưa đối soát với SePay trong handler này |
| Thông báo / TV5 | `POST /api/admin/send-noti`, `GET /api/admin/notifications/manual`, `POST /api/admin/notifications/prepare-batch`, `POST /api/admin/notifications/batch/send` | `NotifModal` dùng API gửi trực tiếp. Hai API gửi theo lô hiện dùng dữ liệu session, cần chốt lại với UI |

Rà thêm khi tích hợp các luồng cũ gồm `GET /admin/home`, `GET/POST /admin/change-password` và thao tác đồng bộ căn hộ trong `ResidentController.java`. Chủ module xác nhận giữ hay thay consumer.

### PR-03-FINAL-FIX — DRAFT, TV1 và TV3 rà soát

- `POST /api/admin/users/delete/{id}` và `POST /api/admin/users/deactivate/{id}` trả `409` khi có hóa đơn chưa trả liên quan nhưng thiếu snapshot đại diện. Admin cần đối soát. `POST /api/admin/users/batch/delete` ghi các ID cần đối soát trong `reconciliationRequiredIds` và `failedIds`. Batch vẫn trả `200` nếu có thao tác thành công trong cùng lượt.
- `GET /api/user/legacy-bills` chỉ trả hóa đơn chưa trả có snapshot đại diện trùng với cư dân đăng nhập. Hóa đơn chưa xác định đại diện có thể giữ tài khoản chờ đối soát nhưng không được trả cho cư dân. Khi hết hóa đơn được xác định và hết mục cần đối soát, quyền giới hạn bị thu hồi.
- `POST /api/bills/{id}/mark-paid` và `POST /api/admin/bills/{id}/confirm-payment` yêu cầu quyền admin ở Backend. `POST /api/payments/process` còn chờ TV4 triển khai. Handler phải dùng `UserService.canRestrictedUserAccessBill` cho từng hóa đơn của tài khoản giới hạn trước khi xử lý thanh toán.

## Lời gọi frontend thiếu mapping hoặc chưa nối

| Phạm vi | Dấu vết trong mã | Người chốt |
|---|---|---|
| Hóa đơn tiện ích | `GET /api/utility-bills`, `POST /api/utility-bills/generate`, `GET /api/fee-units`, `POST /api/bills/batch`. Hai màn hình chưa gắn route | TV3, TV2, TV5 |
| Hành động quản trị bổ sung | `POST /api/bills/batch-update-status`, `GET /api/admin/export/bills`, `GET /api/export/apartments`, `GET /api/export/users`. Bảng bill còn tham chiếu `/admin/activate/{id}` | TV3, TV2, TV1, TV5 theo module |
| Thanh toán cư dân | `POST /api/payments/process` nằm ở handler chưa nối từ modal. Matcher `/api/webhook/sepay` xuất hiện ở security | TV4, TV3, TV1, TV5 |
| Navbar và thông báo theo lô | `/api/notifications/check`, `/api/notifications/mark-as-read`, `/api/notifications/mark-as-read/{id}`, `/api/notifications/delete/{id}`, `POST /api/admin/users/batch/notify` | TV5, TV1, TV2 |

## Quyết định chờ duyệt

### INT-06A — Household API (DRAFT, TV2 duyệt)

Đối chiếu tĩnh tại `origin/feat/tv2/residence-transition` (`a9a7fb7`). Các trường mới trong DTO thuộc nhánh TV2, chưa merge vào `main` và chưa được TV5 kiểm thử runtime.

| Method và đường dẫn | Request | Phản hồi |
|---|---|---|
| `POST /api/admin/households` | `CreateHouseholdRequest` | HTTP 201, `HouseholdResponse` |
| `GET /api/admin/apartments/{apartmentId}/households` | `apartmentId` trên đường dẫn | Danh sách `HouseholdResponse` |

- `CreateHouseholdRequest` bắt buộc có `apartmentId`, `headResidentId`, `startDate` (`LocalDate`) và `residenceType`. `previousMembershipId` và `occupancyType` là tùy chọn.
- `HouseholdResponse` gồm `id`, `apartmentId`, `occupancyType`, `startDate`, `endDate`, `initialFeeStatus` (`PENDING`, `COMPLETED`, `NEEDS_REVIEW`, hoặc `null` với bản ghi legacy chưa đối soát).
- `residenceType` là loại cư trú của thành viên. `occupancyType` là hình thức ở của hộ, gồm `OWNER_OCCUPIED` (chủ ở) và `RENTAL` (thuê). Khi tạo hộ, thiếu `occupancyType` hoặc truyền `null` thì mặc định `OWNER_OCCUPIED`. Dữ liệu lịch sử cần đối soát riêng, không suy diễn theo mặc định của request tạo mới.
- Các mã lỗi nghiệp vụ đã quan sát qua đối chiếu tĩnh gồm HTTP 400, 403, 404 và 409. Điều kiện và payload lỗi đầy đủ còn chờ TV2 xác nhận.

### INT-06B.1 — Tích hợp TV2–TV3 `InitialFeeService` (DRAFT — TV5 đã duyệt phương án, chờ nghiệm thu tích hợp)

- Giao diện tích hợp nội bộ: `InitialFeeService.ensureInitialFees(Long householdId, LocalDate effectiveFrom)`.
  - TV2 (`HouseholdService`) kích hoạt ngay khi tạo hộ có `startDate <= today` (theo `Clock` dự án `Asia/Ho_Chi_Minh`, gồm cả lịch nhập lùi ngày), hoặc khi đồng bộ ngày hiệu lực (`synchronizeApartmentStatuses`) cho các hộ đang ở trạng thái `InitialFeeStatus.PENDING` đã tới ngày cư trú. Không gọi lại khi chỉ thêm thành viên (`addMember`), đổi trạng thái cư trú/tạm vắng hoặc sửa thông tin thông thường.
  - TV3 (`DefaultInitialFeeService`) trả `InitialFeeResult` theo từng khoản (`CREATED`, `ALREADY_EXISTS` luôn có `billId != null`, `WAITING_FOR_PERIOD`, `NEEDS_REVIEW`, `NOT_APPLICABLE` phân biệt `GENUINELY_NOT_APPLICABLE` và `INVALID_DATA_OR_EFFECTIVE_DATE`), lưu yêu cầu chờ trong `pending_initial_fee_requests` và tự retry idempotent các khoản `WAITING_FOR_PERIOD` khi mở đợt thu bắt buộc (`QL`, `DV`).
- Ba trạng thái tổng hợp `Household.initialFeeStatus` (`InitialFeeStatus`):
  - `NEEDS_REVIEW`: Có ít nhất một khoản `NEEDS_REVIEW` (như khoản `THUE` của hộ `RENTAL`, hóa đơn hiện có đã `CANCELLED`, thiếu đại diện/diện tích), dữ liệu/ngày hiệu lực không hợp lệ (`INVALID_DATA_OR_EFFECTIVE_DATE`), hoặc bản ghi legacy thiếu `occupancyType` (không tự suy diễn). Các khoản `NEEDS_REVIEW` không được retry tự động; các khoản `WAITING_FOR_PERIOD` độc lập của cùng hộ vẫn được TV3 xử lý bình thường.
  - `PENDING`: Không có `NEEDS_REVIEW` nhưng chưa tới ngày cư trú hiệu lực hoặc còn ít nhất một khoản `WAITING_FOR_PERIOD`.
  - `COMPLETED`: Tất cả khoản phí áp dụng cho hộ đều `CREATED` hoặc `ALREADY_EXISTS` hợp lệ (kèm các khoản thực sự không áp dụng `GENUINELY_NOT_APPLICABLE`, ví dụ hộ `OWNER_OCCUPIED` thay thế giữa kỳ không chịu trùng `QL`/`DV` của hộ đầu kỳ). Khi TV3 retry thành công đợt thu còn thiếu, `HouseholdInitialFeeStatusService` đồng bộ lại `Household.initialFeeStatus` để hộ không giữ `PENDING` vô thời hạn.
- Với phí bắt buộc theo căn và kỳ (`QL`, `DV`), khóa chống trùng DB là `(issue_apartment_id, billing_period, fee_code)` (hộ đầu kỳ hoặc hộ đầu tiên vào căn trong kỳ chịu phí; không chia ngày, tạm vắng không đổi phí). Đóng góp tự nguyện (`CONTRIBUTION`) chống trùng theo `(household_id, campaign_id)`, bắt buộc khớp đợt `FeeCampaign` đang `OPEN`, `mandatory = false` và có xác nhận tham gia; hộ không tham gia không bị ghi công nợ.
- Scheduler tiếp tục mặc định tắt (`bluemoon.scheduling.enabled=false`) cho đến khi TV5 nghiệm thu tích hợp và full regression đạt yêu cầu.
- **Phạm vi.** V1 gồm phí quản lý, phí dịch vụ, đóng góp tự nguyện và các chức năng bắt buộc của đề bài. V2 gồm gửi xe và thu hộ điện, nước, internet. Phí ô tô là 1.200.000 VNĐ/xe/tháng. SePay thực tế là phần mở rộng đã thống nhất. Phí thuê thuộc nghiệp vụ bổ sung cho `RENTAL`. [Nhật ký](TASK_LOG.md) · [Checklist học phần](COURSE_CHECKLIST.md)

### Các điểm chờ khác

- **TV1–2.** Role ở JWT và DB, quyền theo căn hộ, quyền quản trị, vòng đời phiên, trường hồ sơ được phép trả/sửa và cách biểu diễn các ID.
- **TV3–4.** Mã tham chiếu, kiểu dữ liệu tiền, danh sách trạng thái, quyền xác nhận tay, dữ liệu đầu vào/đầu ra của lịch sử và thống kê.
- **TV1, TV3–5.** Method/URL webhook, cách xác minh theo nhà cung cấp, khóa giao dịch duy nhất, cách xử lý giao dịch lặp/lệch và trạng thái trả về.
- **TV5 và mọi chủ API.** Base URL và prefix `/api`, hành vi lỗi, cấu trúc phân trang/lọc, timezone, việc dùng API client chung, và chốt tương thích cho consumer đã có.

Mỗi endpoint chuyển khỏi DRAFT sau khi có người quản lý, consumer rà soát và ghi rõ method, URL, auth, params/body, response và lỗi. Ví dụ dùng dữ liệu giả. Tham chiếu [yêu cầu](REQUIREMENTS.md), [ERD](ERD.md) và [kế hoạch test](TEST_PLAN.md).
