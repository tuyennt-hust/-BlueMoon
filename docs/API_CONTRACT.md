# API contract BlueMoon — DRAFT

**Trạng thái DRAFT, trừ các mục đã ghi rõ phê duyệt.** TV5 điều phối. TV1–4 và các bên gọi API duyệt theo module. Bảng dưới đây ghi mapping và lời gọi thấy trong NHIỆM VỤ 01. Từng method, tham số, payload, status, quyền và hành vi cần được xác minh trước khi dùng làm contract triển khai.

## Quy ước lỗi đăng nhập — đã thống nhất TV1/TV5

`POST /api/auth/login` trả `200 OK`, `Content-Type: application/json` và JSON `{\"token\":\"<JWT>\"}` khi đăng nhập hợp lệ. Khi username hoặc password không hợp lệ, API trả `401 Unauthorized` với JSON `{\"code\":\"AUTH_INVALID_CREDENTIALS\",\"message\":\"Invalid username or password\"}`. Không phân biệt tài khoản không tồn tại với password sai.

Tài khoản bị vô hiệu hóa chỉ trả `403 Forbidden` với `{\"code\":\"AUTH_ACCOUNT_DISABLED\",\"message\":\"Account is disabled\"}` sau khi đã xác minh đúng mật khẩu; nếu mật khẩu không đúng thì vẫn trả lỗi `401` chung. Lỗi hệ thống xác thực trả `500 Internal Server Error` với `{\"code\":\"AUTH_SYSTEM_ERROR\",\"message\":\"Authentication service error\"}`. Chỉ dùng `503 Service Unavailable` khi xác định dịch vụ xác thực hoặc database tạm thời không khả dụng. Không trả exception message, stack trace hoặc thông tin hệ thống cho client.

Frontend đọc token từ `response.token` và không ghi dữ liệu xác thực vào console/log.

### Chuẩn hóa authority và quyền truy cập — TV5 phê duyệt tại TV1-FINAL-02

JWT mới và Spring Security dùng hai authority `ROLE_ADMIN` và `ROLE_USER`. Role database `ADMIN` ánh xạ sang `ROLE_ADMIN`. `USER` và `RESIDENT` trong dữ liệu cũ ánh xạ sang `ROLE_USER`. Role thiếu, rỗng hoặc không hỗ trợ khiến xác thực thất bại. `residentAccessRestricted` và điều kiện nghiệp vụ tiếp tục giới hạn quyền truy cập hóa đơn cũ.

Với yêu cầu đến API được bảo vệ, thông tin xác thực thiếu hoặc không hợp lệ trả `401 Unauthorized`. Tài khoản đã xác thực nhưng thiếu quyền truy cập trả `403 Forbidden`. Mã lỗi riêng của `POST /api/auth/login` áp dụng theo mục Quy ước lỗi đăng nhập phía trên.

### FINAL-02B — Bootstrap admin V1.0 (DRAFT, TV1/TV5 rà soát)

Bootstrap chạy khi khởi động backend và mặc định tắt. Khi bật trong profile cấp tài khoản `admin-bootstrap`, backend kiểm tra cấu hình được cấp trước khi ghi, chỉ tạo quản trị viên đầu tiên và lưu mật khẩu đã băm. Tài khoản đã có được giữ nguyên. [Hướng dẫn cấp tài khoản và xử lý tài khoản seed cũ](../LOCAL_SETUP.md#tạo-quản-trị-viên-đầu-tiên)

Đăng nhập admin tiếp tục qua `POST /api/auth/login` với `ROLE_ADMIN` và quy ước HTTP hiện hành.

### FINAL-03 — Đổi mật khẩu (DRAFT, TV1/TV5)

`POST /api/user/change-password` và alias admin `POST /admin/change-password` đổi mật khẩu cho tài khoản đang xác thực. Body gồm `oldPassword` và `newPassword`. Client cũ có thể gửi `userId` của chính mình. ID khác trả `403`. Thiếu xác thực hợp lệ trả `401`. Mật khẩu hiện tại sai hoặc trường mật khẩu không hợp lệ trả `400` với mã lỗi trong `error`. Thành công trả `200` với `message: "success"`.

Checkout SePay yêu cầu cấu hình QR, tài khoản nhận tiền và khóa xác thực webhook trước khi tạo giao dịch chờ. Thiếu cấu hình trả `409`. Trạng thái thanh toán tiếp tục cập nhật từ đối soát webhook hoặc nghiệp vụ xác nhận tay.

## API hiện thấy trong mã

**Chính sách OTP V1.0 — TV5 phê duyệt theo phương án B.** Quyết định áp dụng cho HEAD `55126a64603b97aaafe68071065a16d8c8567162` với CI `49052008477`. TV5 chịu trách nhiệm nghiệm thu tích hợp. Review của TV1 với tư cách phụ trách OTP và bên gọi API còn chờ ghi nhận trong PR trước khi merge. [Biên bản phê duyệt trên PR #19](https://github.com/tuyennt-hust/-BlueMoon/pull/19#issuecomment-7663855725)

Đăng ký và đặt lại mật khẩu dùng mã và bộ đếm riêng. OTP hết hạn sau năm phút và chỉ dùng một lần. Hệ thống tiêu thụ mã sau khi cập nhật tài khoản thành công. Tối đa ba lượt gửi theo định danh và mục đích, vượt hạn mức trả HTTP `429`. Hạn mức được khôi phục sau năm phút tính từ lượt gửi được chấp nhận gần nhất.

V1.0 chạy một JVM backend. Khóa và cache OTP có phạm vi nội tiến trình. Thông báo UI riêng cho HTTP `429` chuyển FINAL-06. Nghiệm thu gửi email thật và delivery SePay thật vẫn **BLOCKED**.

| Module / chủ trì | Method và đường dẫn | Quan sát từ báo cáo |
|---|---|---|
| Auth / TV1 | `POST /api/auth/login` | `AuthController` xác thực và trả JWT. UI lưu token và chọn route |
| Đăng ký / TV1 | `POST /api/auth/register`, `GET /api/auth/send-otp`, `POST /api/auth/resend-otp`, `POST /api/auth/verify-otp` | Dữ liệu tạm giữ trong session. Hai endpoint gửi dùng chung hạn mức ba lượt cho email đăng ký và trả `429` khi vượt hạn mức. OTP được tiêu thụ sau khi tạo tài khoản thành công |
| Mật khẩu / TV1 | `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`, `GET/POST /api/user/change-password` | OTP đặt lại gắn với tài khoản và email hồ sơ. Gửi OTP đặt lại trả `429` khi vượt ba lượt. Lưu mật khẩu thành công tiêu thụ OTP. Đổi mật khẩu trong hồ sơ dùng tài khoản của phiên hiện tại |
| Hồ sơ / TV1 | `GET /api/user/home` | Dựa trên danh tính request, trả thông tin tài khoản và `resident`. Hồ sơ và payment dùng để đọc căn hộ |
| Quản trị user / TV1, TV2 | `GET /api/admin/users`, `POST /api/admin/users/add`, `GET/POST /api/admin/users/edit/{id}`, `GET /api/admin/users/resident-info/{userId}`, `POST /api/admin/users/activate/{id}`, `POST /api/admin/users/deactivate/{id}`, `POST /api/admin/users/delete/{id}`, `POST /api/admin/users/batch/activate`, `POST /api/admin/users/batch/delete` | Đường quản trị tài khoản và cư dân. Kiểm tra thống nhất `id`, `userId` và `residentId` |
| Căn hộ / TV2 | `GET /api/apartments/list`, `GET /api/apartments/filter`, `GET /api/apartments/floors`, `POST /api/apartments/batch-update-status` | API quản trị. Xem FINAL-02A dưới mục INT-R01 |
| CRUD căn hộ / TV2 | `GET /api/admin/apartment-list`, `POST /api/admin/apartment-list/add-apartment`, `POST /api/admin/apartment-list/edit-apartment`, `GET /api/admin/apartment-list/edit-apartment/{id}`, `GET /api/admin/apartment-list/residents/{apartmentId}`, `DELETE /api/admin/apartment-list/delete/{id}` | API quản lý căn hộ và lấy dữ liệu cư dân theo ID căn hộ |
| Hồ sơ căn hộ / TV2 | `GET /api/user/apartment-detail?apartmentNumber={apartmentNumber}` | Trả `apartment`, `residents`, `bills`. Cư dân có thể bỏ số căn để dùng căn của hộ đang cư trú. Admin tra theo số căn. Xem INT-R01 bên dưới |
| Lọc cư dân / TV2 | `GET /api/residents/filter`, `GET /api/residents/admin/filter` | Cả hai yêu cầu `ROLE_ADMIN`. Bảng admin dùng nhánh `/admin/filter` |
| Hóa đơn / TV3 | `GET/POST /api/admin/bills`, `GET/DELETE /api/admin/bills/{id}`, `PUT /api/admin/bills/edit/{id}`, `GET /api/bills/filter` | Danh sách, tạo, sửa, xóa và lọc. Soát nhất quán liên kết căn hộ và dữ liệu tiền/hạn |
| Hóa đơn, mapping khác / TV3, TV4 | `GET /api/bills/list`, `GET/DELETE /api/bills/{id}`, `POST /api/bills/{id}/mark-paid` | Có mapping, chưa thấy consumer ở route React hiện hành theo báo cáo. Thống nhất với API quản trị trước khi gắn consumer |
| Xác nhận tay / TV3, TV4 | `POST /api/admin/bills/{id}/confirm-payment` | `AdminBillController` gọi `BillService`. Có nhánh ghi nhận thủ công, chưa đối soát với SePay trong handler này |
| Thông báo / TV5 | `POST /api/admin/send-noti`, `GET /api/admin/notifications/manual`, `POST /api/admin/notifications/prepare-batch`, `POST /api/admin/notifications/batch/send` | `NotifModal` dùng API gửi trực tiếp. Hai API gửi theo lô hiện dùng dữ liệu session, cần chốt lại với UI |

Rà thêm khi tích hợp các luồng cũ gồm `GET /admin/home`, `GET/POST /admin/change-password` và thao tác đồng bộ căn hộ trong `ResidentController.java`. Chủ module xác nhận giữ hay thay consumer.

### PR-03-FINAL-FIX — DRAFT, TV1 và TV3 rà soát

- `POST /api/admin/users/delete/{id}` và `POST /api/admin/users/deactivate/{id}` trả `409` khi có hóa đơn chưa trả liên quan nhưng thiếu snapshot đại diện. Admin cần đối soát. `POST /api/admin/users/batch/delete` ghi các ID cần đối soát trong `reconciliationRequiredIds` và `failedIds`. Batch vẫn trả `200` nếu có thao tác thành công trong cùng lượt.
- `GET /api/user/legacy-bills` dành cho tài khoản đang có quyền cư dân giới hạn. Cư dân thường nhận `403`. Danh sách chỉ trả hóa đơn chưa trả có snapshot đại diện trùng với cư dân đăng nhập. Hóa đơn chưa xác định đại diện có thể giữ tài khoản chờ đối soát nhưng không được trả cho cư dân. Khi hết hóa đơn được xác định và hết mục cần đối soát, quyền giới hạn bị thu hồi.
- `POST /api/bills/{id}/mark-paid` và `POST /api/admin/bills/{id}/confirm-payment` yêu cầu quyền admin ở Backend. `POST /api/payments/process` còn chờ TV4 triển khai. Handler phải dùng `UserService.canRestrictedUserAccessBill` cho từng hóa đơn của tài khoản giới hạn trước khi xử lý thanh toán.

## Lời gọi frontend thiếu mapping hoặc chưa nối

| Phạm vi | Dấu vết trong mã | Người chốt |
|---|---|---|
| Hóa đơn tiện ích | `GET /api/utility-bills`, `POST /api/utility-bills/generate`, `GET /api/fee-units`, `POST /api/bills/batch`. Hai màn hình chưa gắn route | TV3, TV2, TV5 |
| Hành động quản trị bổ sung | `POST /api/bills/batch-update-status`, `GET /api/admin/export/bills`, `GET /api/export/apartments`, `GET /api/export/users`. Bảng bill còn tham chiếu `/admin/activate/{id}` | TV3, TV2, TV1, TV5 theo module |
| Thanh toán cư dân | `POST /api/payments/process` nằm ở handler chưa nối từ modal. Matcher `/api/webhook/sepay` xuất hiện ở security | TV4, TV3, TV1, TV5 |
| Navbar và thông báo theo lô | `/api/notifications/check`, `/api/notifications/mark-as-read`, `/api/notifications/mark-as-read/{id}`, `/api/notifications/delete/{id}`, `POST /api/admin/users/batch/notify` | TV5, TV1, TV2 |

## Thanh toán — quy ước nhóm đã chốt Giai đoạn 2

Phần này ghi quyết định nhóm cung cấp ngày 2026-12-07. Contract tổng thể vẫn là **DRAFT** vì các module khác và payload/response chi tiết chưa được duyệt.

| Method / URL | Auth | Hợp đồng nghiệp vụ |
|---|---|---|
| `POST /api/webhook/sepay` | JWT không bắt buộc; bắt buộc `Authorization: Apikey <API_KEY>` | SePay webhook. API key lấy từ `SEPAY_WEBHOOK_API_KEY`, mapping cấu hình `sepay.webhook-api-key`. Xác thực tại code webhook; URL đã có `permitAll()` trong `HomeSecurity`. Giao dịch lặp theo unique `(provider, provider_transaction_id)` không được ghi nhận/cập nhật bill/gửi thông báo lần hai. |
| `POST /api/payments/bills/{billId}/checkout` | User đăng nhập, quyền theo bill/căn hộ phía backend | Tạo giao dịch `PENDING`, trả thông tin bill, reference và QR. Reference tái sử dụng nguyên `Bill.paymentReferenceCode` dạng `RF` + ID bill + `yyyyMMddHHmmss`; không tự sinh mã khác. |
| `GET /api/payments/transactions/{id}` | User thuộc phạm vi bill hoặc admin | Poll trạng thái giao dịch; response không tiết lộ giao dịch của hộ khác. |
| `GET /api/payments/history` | User theo phạm vi trách nhiệm hoặc admin | Lịch sử hỗ trợ lọc kỳ/khoảng thời gian và phân trang. Admin xem tất cả; chủ hộ hiện tại xem phạm vi trách nhiệm; chủ hộ cũ xem/trả công nợ cũ thuộc mình; thành viên thường không mặc định xem toàn bộ lịch sử hộ. Backend tự suy ra phạm vi, không tin số căn hộ client gửi. |
| `GET /api/admin/payments/statistics` | `ROLE_ADMIN` | Mặc định tháng hiện tại; cho phép kỳ/khoảng thời gian/toàn bộ. Trả tổng phải thu (trừ bill hủy), đã thu (`SUCCESS` của `CASH` + `SEPAY`), còn phải thu và tỷ lệ thu. Tách thống kê theo kỳ bill với dòng tiền theo thời điểm giao dịch. |

`payment_transactions` dùng các trường `id`, `bill_id`, `provider` (`SEPAY`/`CASH`), `provider_transaction_id`, `amount` (`BIGINT`/Java `Long`), `status` (`PENDING`/`SUCCESS`/`FAILED`), `transaction_time`, `created_at`; `UNIQUE(provider, provider_transaction_id)`. Bill hiện có `Double amount`, nên đối soát tạm thời theo số VND nguyên (`Math.round`) cho tới khi TV3 xác nhận chuẩn hóa.

Payload webhook chi tiết cần được đối chiếu với cấu hình SePay đang dùng. Tối thiểu backend phải trích được ID giao dịch nhà cung cấp, nội dung chuyển khoản, số tiền, loại giao dịch và thời điểm; chỉ giao dịch tiền vào có reference khớp và số tiền khớp mới được gạch nợ. Việc xác nhận thủ công cần ghi `provider=CASH`; TV3 phối hợp bổ sung phương thức thanh toán vào luồng `confirmPayment`.

**Điều kiện triển khai quyền cư dân:** entity hiện tại chưa biểu diễn chủ hộ/thành viên hoặc lịch sử cư trú. Các API checkout, lịch sử và poll từ tài khoản cư dân cần trả `409 Conflict` cho tới khi TV2 cung cấp dữ liệu quyền đã duyệt. Không lọc quyền chỉ bằng số căn hộ do client gửi. Chủ hộ cũ và thành viên thường chưa thể phân biệt bằng schema hiện có.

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

#### Đổi chủ hộ từ hồ sơ cư dân (TV5 duyệt phần tra cứu cho TV2-FINAL-FIX)

- `GET /api/user/households/head-change-eligibility` trả HTTP 200 và mảng `householdId` (ví dụ `[21]` hoặc `[]`). Server lấy `residentId` theo tài khoản đang hoạt động của phiên đăng nhập, kiểm tra thành viên đang cư trú, loại chủ hộ hiện tại và hộ đã có yêu cầu `PENDING`. Tài khoản không có hồ sơ cư dân hợp lệ nhận HTTP 403.
- `POST /api/user/households/{householdId}/head-change-requests` dùng ID từ kết quả tra cứu, không cần request body. Server kiểm tra lại trạng thái cư trú và yêu cầu đang chờ trước khi trả HTTP 201 cùng `HeadChangeRequestResponse`.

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

### TV4 payment integration update — DRAFT, cần TV3 và TV5 rà soát

- `POST /api/admin/bills/{id}/confirm-payment` và `POST /api/bills/{id}/mark-paid` tiếp tục yêu cầu ADMIN; điều phối qua `PaymentService.confirmCashPayment`, tạo giao dịch `CASH/SUCCESS`, lưu `recorded_by` và gọi `BillService.settleBill`. Hóa đơn legacy chưa có `paymentReferenceCode` dùng mã đối soát nội bộ `BILL-{Bill.id}`.
- `payment_transactions` bổ sung `recorded_by` nullable. Giao dịch tiền mặt lưu tên admin; SePay để trống. Cần TV3 xác nhận response/audit contract và TV5 duyệt schema.
- `GET /api/admin/payments/statistics` trả `undatedBills` riêng khi thiếu `dueDate`; `count` là số nguyên 64-bit. Hóa đơn không hạn được tính trong all-time, loại khỏi kỳ ngày; `CANCELLED` bị loại khỏi tổng phải thu.
- SePay `transactionDate` dạng `yyyy-MM-dd HH:mm:ss` được hiểu theo `Asia/Ho_Chi_Minh`; ISO có offset được đổi về giờ Việt Nam. Timestamp sai trả payload lỗi. Cần đối chiếu lần cuối với sandbox SePay.
- Callback trùng cùng `(provider, provider_transaction_id)` là một giao dịch. ID giao dịch khác đến khi bill đã `PAID` được lưu `FAILED`, không settle lần hai. Reference không khớp bill trả `unmatched`, không tạo transaction.

### D03 — Danh mục phí, đợt thu, phí ban đầu chờ xử lý và lập lô hóa đơn (DRAFT, TV3 ghi theo implementation; TV5 review khi nghiệm thu)

Ghi theo mã tại `feature/tv3-billing` (`AdminFeeTypeController`, `AdminFeeCampaignController`, `AdminBillController.issueBatch`, `FeeTypeService`, `FeeCampaignService`). Không đổi Backend để khớp giao diện. Consumer: `FrontEnd/src/views/admin/bill/` (`FeeTypeManager.jsx`, `FeeCampaignManager.jsx`, `PeriodBatchForm.jsx`, `BillModal.js`) qua `billingApi.js`.

**Quy ước chung cho bốn nhóm API**

- **Quyền:** prefix `/api/admin/**` yêu cầu `ROLE_ADMIN` (`HomeSecurity`). Gửi `Authorization: Bearer <JWT>`. Yêu cầu chưa xác thực hoặc thông tin xác thực đã mất hiệu lực trả `401`. Tài khoản đã xác thực nhưng thiếu quyền quản trị trả `403`.
- **Lỗi nghiệp vụ:** body là **chuỗi tiếng Việt** (`text/plain`), không phải JSON. `IllegalArgumentException` → `400`, `IllegalStateException` → `409`. Không tìm thấy bản ghi theo `{id}` hiện trả `400` (không phải `404`).
- **Lỗi Bean Validation:** vi phạm `@NotBlank`, `@NotNull`, `@Positive`, `@NotEmpty` hoặc `@Future` → `400` với body lỗi mặc định của Spring (JSON, không có thông điệp nghiệp vụ).
- **Lỗi định dạng (quan sát tĩnh, cần TV5 chốt):** JSON sai định dạng, enum không hợp lệ, `YearMonth` hoặc `LocalDate` sai (ví dụ `period=2026-13`, `status=FOO`) là `RuntimeException`. `GlobalExceptionHandler` chuyển các lỗi này thành `500`, kèm chuỗi `Runtime Exception occurred: …`. UI kiểm tra định dạng trước khi gửi.
- **Định dạng dữ liệu:** kỳ thu `YYYY-MM`, ngày `YYYY-MM-DD`, thời điểm `LocalDateTime` ISO không múi giờ (giờ Việt Nam). Tiền là số nguyên VNĐ (`Long`).

#### Danh mục khoản thu — `/api/admin/fee-types`

| Method / URL | Request | Response thành công | Lỗi |
|---|---|---|---|
| `GET /api/admin/fee-types?mandatory={bool}&activeOnly={bool}` | Hai query đều tùy chọn. `activeOnly=true` chỉ lấy `active=true`. `mandatory` lọc đúng giá trị | `200`, mảng `FeeType` (không phân trang, thứ tự không cam kết) | 401/403 |
| `GET /api/admin/fee-types/{id}` | — | `200`, `FeeType` | `400` `Không tìm thấy loại khoản thu` |
| `POST /api/admin/fee-types` | `{feeCode, name, unit, defaultAmount?, mandatory, description?}` | `201`, `FeeType` (`active=true`) | `400` sai định dạng/độ dài; `409` `Mã loại khoản thu đã tồn tại: {CODE}` |
| `PUT /api/admin/fee-types/{id}` | `{name, unit, defaultAmount?, mandatory, active?, description?}` (không có `feeCode`) | `200`, `FeeType` | `400` không tìm thấy hoặc dữ liệu sai |

- **`FeeType`:** `{id, feeCode, name, unit, defaultAmount|null, mandatory, active, description|null}`.
- **Quy tắc mã phí:** `feeCode` được `trim` và in hoa, phải khớp `^[A-Z0-9_-]{1,32}$` và là duy nhất (không phân biệt hoa/thường). Không đổi được mã phí sau khi tạo.
- **Độ dài và số tiền:** `name` ≤ 120 ký tự, `unit` ≤ 40, `description` ≤ 255. `defaultAmount` là `null` (không cố định) hoặc số nguyên `> 0`.
- **Cập nhật:** `PUT` ghi đè toàn bộ trường được phép, nên `defaultAmount` hoặc `description` gửi `null` sẽ bị xóa. Bỏ `active` (`null`) thì giữ nguyên trạng thái hoạt động.
- **Không có `DELETE`:** khi ngừng dùng thì đặt `active=false`. Loại phí ngừng hoạt động không dùng được khi tạo hoặc mở lại đợt thu.

#### Đợt thu — `/api/admin/fee-campaigns`

| Method / URL | Request | Response thành công | Lỗi |
|---|---|---|---|
| `GET /api/admin/fee-campaigns?period={YYYY-MM}&feeCode={code}&status={OPEN\|CLOSED}` | Các query đều tùy chọn, kết hợp theo AND. `feeCode` không phân biệt hoa/thường | `200`, mảng `FeeCampaign` | 401/403; `500` nếu `period`/`status` sai định dạng |
| `GET /api/admin/fee-campaigns/{id}` | — | `200`, `FeeCampaign` | `400` `Không tìm thấy đợt thu` |
| `POST /api/admin/fee-campaigns` | `{campaignCode, name, feeCode, period, dueDate, defaultAmount?, mandatory, description?}` | `201`, `CampaignActionResult` | `400` sai dữ liệu, loại phí không tồn tại hoặc đã ngừng, `mandatory` lệch `FeeType`; `409` trùng `campaignCode` hoặc đã có đợt bắt buộc `OPEN` cùng `(period, feeCode)` |
| `POST /api/admin/fee-campaigns/{id}/close` | Không có body | `200`, `FeeCampaign` (`status=CLOSED`) | `400` không tìm thấy; `409` `Đợt thu đã đóng trước đó` |
| `POST /api/admin/fee-campaigns/{id}/reopen` | Không có body | `200`, `CampaignActionResult` | `400` không tìm thấy; `409` đợt đang mở, loại phí đã ngừng, cờ bắt buộc không còn khớp, hoặc đã có đợt bắt buộc khác `OPEN` cùng kỳ và mã phí |

- **`FeeCampaign`:** `{id, campaignCode, name, feeCode, billingPeriod, dueDate, defaultAmount|null, mandatory, status, description|null, createdAt}`. Không trả `feeType` và `openMandatoryKey`.
- **`CampaignActionResult`:** `{campaign: FeeCampaign, retriedPendingItems: Item[]}`.
  - `Item` gồm `{feeCode, status, billId|null, reason|null, notApplicableReason|null}`.
  - `Item.status` thuộc `CREATED`, `ALREADY_EXISTS`, `WAITING_FOR_PERIOD`, `NEEDS_REVIEW`, `NOT_APPLICABLE`.
  - Jackson có thể trả thêm cờ dẫn xuất `invalidDataOrEffectiveDate`, `genuinelyNotApplicable`; consumer không nên phụ thuộc vào hai cờ này.
- **Kiểm tra khi tạo:** `campaignCode` được `trim`, khớp `^[A-Za-z0-9_-]{1,64}$` và là duy nhất. `name` ≤ 160 ký tự, `description` ≤ 255. `defaultAmount` là `null` hoặc `> 0`. `dueDate` chỉ bắt buộc có, không yêu cầu sau hôm nay.
- **Tính chất bắt buộc:** loại phí phải `active` và `mandatory` của đợt phải trùng `FeeType.mandatory`. Mỗi `(period, feeCode)` chỉ có một đợt **bắt buộc** `OPEN`, được bảo vệ bằng khóa bi quan và unique `uq_fee_campaign_open_mandatory`. Đợt tự nguyện không giới hạn số lượng.
- **Xử lý lại phí chờ:** chỉ đợt **bắt buộc** khi tạo hoặc mở lại mới xử lý lại các yêu cầu `WAITING_FOR_PERIOD` cùng kỳ và mã phí. Đợt tự nguyện trả `retriedPendingItems: []`.
- **Hóa đơn đóng góp:** đợt tự nguyện đang `OPEN` là nguồn hợp lệ cho bill `CONTRIBUTION` (`campaignId` = `campaignCode`). Đóng đợt chặn phát hành đóng góp mới.

#### Phí ban đầu chờ xử lý — `GET /api/admin/fee-campaigns/pending-initial-fees?status={status}`

- **Request:** `status` tùy chọn, thuộc `WAITING_FOR_PERIOD`, `NEEDS_REVIEW`, `COMPLETED`, `SKIPPED`. Giá trị khác hiện trả `500`.
- **Response `200`:** mảng `{id, householdId, effectiveFrom, billingPeriod, feeCode, status, billId|null, reason|null, createdAt, updatedAt}`.
  - Có `status`: sắp xếp theo `id` tăng dần.
  - Không có `status`: trả tất cả, thứ tự không cam kết.
- **Chỉ đọc:**
  - Chưa có API sửa, ép phát hành hoặc retry thủ công.
  - Khoản `WAITING_FOR_PERIOD` tự xử lý khi mở đợt bắt buộc cùng kỳ và mã phí.
  - Khoản `NEEDS_REVIEW` không được retry tự động.

#### Lập lô hóa đơn định kỳ — `POST /api/admin/bills/batch`

- **Request:** `{apartmentNumbers: string[] (≥1), period: "YYYY-MM", billType, description, amount, dueDate}`.
  - `billType` chỉ nhận `FIXED_COST` hoặc `SERVICE_COST`; loại khác → `400` `Lô định kỳ chỉ nhận phí quản lý hoặc dịch vụ`.
  - `description` không được rỗng (`@NotBlank`).
  - `amount` là tổng tiền cố định trên một hóa đơn, theo VNĐ nguyên và `> 0`. Lô áp dụng cùng tổng tiền cho các căn đã chọn.
  - `dueDate` phải sau hôm nay (`@Future`).
- **Response `200`:** `{created, alreadyExists, failed, errors: [{apartmentNumber, reason}]}`. `failed = errors.length`.
- **Xử lý từng căn:**
  - Số căn được `trim`; mục rỗng được ghi lỗi `Số căn hộ không được để trống`.
  - Mỗi căn được lưu riêng, không rollback các căn đã lưu khi căn khác lỗi.
  - Lỗi nghiệp vụ của một căn ghi vào `errors[].reason`. Lỗi DB ghi `Không lưu được hóa đơn; có thể thử lại`.
- **Lũy đẳng:**
  - Chống trùng theo khóa `(issue_apartment_id, billing_period, fee_code)`.
  - Gửi lại cùng lô trả `created = 0` và tăng `alreadyExists`, không tạo bản ghi trùng.
  - Căn lặp trong cùng request được tính `alreadyExists` ở lần thứ hai.
- **Lỗi cả request:** `400` khi vi phạm validation hoặc sai `billType`; 401/403 theo quy ước chung.

#### D01 — Link thông báo hóa đơn (`Notification.linkAPI`)

- **Link mới:** thông báo phát hành hóa đơn, nhắc hạn và xác nhận thanh toán do `BillService` tạo đều dùng `/user/payment?billId={billId}`.
  - Trước đây hai link là `/bills/{id}/payment` và `/user/apartment-detail`, không khớp route React.
  - `notificationDestination` giữ `?billId=` trên route `/user/payment`.
  - Thông báo thủ công của admin vẫn để `linkAPI = null`, không bị chuyển sang trang thanh toán.
- **Quyền và trạng thái:** `billId` trên URL chỉ là gợi ý điều hướng. Quyền sở hữu và trạng thái hóa đơn do `POST /api/payments/bills/{billId}/checkout` kiểm tra (đại diện snapshot hoặc tài khoản giới hạn, chặn `PAID` và `CANCELLED`). TV4 đọc `billId` và hiển thị đúng hóa đơn hoặc trạng thái đã thanh toán.
- **Thông báo cũ:** sau khi đánh dấu đã đọc, `/bills/{id}/payment` với ID số dương mở `/user/payment?billId={id}`. `/user/apartment-detail` thiếu định danh hóa đơn nên hiển thị hướng dẫn. Giá trị đã lưu được giữ lại.
- **Trang thanh toán:** dùng căn hộ hiện hành từ API chi tiết căn hộ và bổ sung hóa đơn chưa trả từ `GET /api/user/assigned-unpaid-bills` theo ID hóa đơn. Bảng hiển thị số căn tại thời điểm phát hành. Link thông báo có thể mở hóa đơn được cấp theo snapshot của căn cũ. Tài khoản giới hạn tra `/api/user/legacy-bills`. Modal đóng và làm mới nếu hóa đơn không còn trong danh sách được cấp hoặc phiên mất quyền. Việc đóng modal ở hai trường hợp này không xác nhận giao dịch thành công.

### INT-R01 — Quyền đọc chi tiết căn hộ (DRAFT, TV1/TV2/TV5)

`GET /api/user/apartment-detail` dùng thành viên Household còn hiệu lực của tài khoản theo ngày hiện tại và múi giờ dự án. Phản hồi `200` của cư dân chỉ gồm căn hiện hành, cư dân còn hiệu lực trong hộ và các hóa đơn có snapshot đại diện trùng với cư dân đăng nhập. Hóa đơn phải thuộc căn hiện hành lúc phát hành và, nếu có ID hộ, phải thuộc hộ hiện hành. Các ID bill/cư dân trên `apartment` khớp tập bản ghi trả về.

- Ứng viên trả danh sách thành viên còn hiệu lực cho mọi thành viên đủ điều kiện xem căn hiện hành. Mỗi mục `residents` gồm `id`, `fullName`, `householdRole`, `presenceStatus`. Phản hồi quản trị giữ cấu trúc hiện có.
- Cư dân thiếu hồ sơ hoặc membership hiệu lực, có quyền giới hạn hoặc yêu cầu căn ngoài phạm vi nhận `403`. Request thiếu hoặc có thông tin xác thực không hợp lệ nhận `401` theo quy ước TV1.
- Admin phải gửi `apartmentNumber`. Thiếu tham số trả `400`, số căn không tồn tại trả `404`.

### FINAL-02A — Quyền đọc dữ liệu và căn hộ legacy (DRAFT, TV1/TV2/TV3/TV4/TV5)

| API | Phạm vi |
|---|---|
| `/api/apartments/list`, `/api/apartments/filter`, `/api/apartments/floors` | `ROLE_ADMIN`. Danh sách và lọc trả `type: null` nếu dữ liệu cũ thiếu loại căn. |
| `/api/bills/list`, `/api/bills/filter`, `/api/bills/{id}` | `ROLE_ADMIN`. API lịch sử dành cho cư dân vẫn áp dụng quyền theo snapshot riêng. |
| `GET /api/user/assigned-unpaid-bills` | Tài khoản cư dân thường đang hoạt động, có liên kết cư dân. Trả `200` với mảng hóa đơn `UNPAID` có snapshot đại diện trùng với cư dân xác thực, kể cả khi đã chuyển căn. Nếu không có hóa đơn phù hợp, trả mảng rỗng. |
| `/api/admin/apartments/{apartmentId}/households`, `/api/admin/households/{householdId}/members` | `ROLE_ADMIN`. |
| `GET /api/residents/filter` | `ROLE_ADMIN`. Kết quả legacy có dữ liệu cư dân và liên kết căn hộ. |
| `GET /api/user/households/head-change-eligibility`, `POST /api/user/households/{householdId}/head-change-requests` | Hộ và membership phải còn hiệu lực. Yêu cầu ngoài phạm vi hoặc hộ không tồn tại trả cùng `403`. |

Thông tin xác thực thiếu hoặc không hợp lệ trả `401`. Tài khoản đã xác thực nhưng thiếu quyền trả `403`.

- Theo chính sách FINAL-02A-FIX, thành viên hiện hành chỉ xem thông tin cơ bản của người cùng hộ. Khi chuyển căn, quyền đọc hóa đơn lịch sử dựa vào snapshot lúc phát hành. API hóa đơn chỉ trả trường hóa đơn, gồm số căn tại thời điểm phát hành, và giữ quyền đọc hồ sơ căn/hộ ở API chi tiết riêng. Tài khoản giới hạn tiếp tục dùng `/api/user/legacy-bills`. Checkout giữ bộ kiểm tra hiện có.
- Thiếu snapshot hoặc dữ liệu không đủ để xác định một đại diện thì cư dân không được xem. Admin đối soát trường hợp này. TV2/TV3 duyệt quy trình đối soát.
- TV1/TV2/TV3/TV4/TV5 rà contract theo module. TV1/TV2/TV5 duyệt điều kiện yêu cầu đổi đại diện.

### INT-07B — Thống kê khoản thu theo kỳ (DRAFT, TV3/TV4/TV5)

`GET /api/admin/fee-statistics?from=YYYY-MM&to=YYYY-MM&feeCode={code}` yêu cầu `ROLE_ADMIN`. `from`, `to` bắt buộc và tính cả hai đầu. `feeCode` tùy chọn. Thiếu kỳ, kỳ sai định dạng hoặc `from > to` trả `400`. Quy ước `401`/`403` theo TV1.

- Phí định kỳ nhóm theo kỳ và mã `QL`/`DV`. Hóa đơn đóng góp nhóm theo mã đợt tự nguyện và lọc theo kỳ của đợt. Đợt tự nguyện chưa có hóa đơn trả dòng bằng 0. Hóa đơn thiếu cả khóa kỳ/loại lẫn khóa đợt nằm ngoài báo cáo.
- `householdCount` đếm `householdId` khác nhau trên hóa đơn `UNPAID` hoặc `PAID`. `paidHouseholdCount` đếm hộ đã trả mọi hóa đơn còn hiệu lực trong dòng. Hóa đơn đủ căn cứ về kỳ/đợt nhưng thiếu hộ có thể tính tiền, không tăng số hộ.
- `receivable` là tổng tiền hóa đơn còn hiệu lực; `collected` lấy giao dịch `SUCCESS` đầu tiên theo ID của từng hóa đơn `PAID`. `paidBillsWithoutTransaction` đếm hóa đơn `PAID` thiếu giao dịch để đối soát.
- `outstanding = receivable - collected` có thể khác tổng `outstandingBills` khi hóa đơn đã trả thiếu giao dịch thành công. `outstandingBills` gồm `{billId, householdId, apartmentNumber, amount}` của các hóa đơn `UNPAID`.
- Tổng đã thu là số lũy kế của tập hóa đơn thuộc kỳ được chọn, gồm cả tất toán sau kỳ. Báo cáo dòng tiền theo ngày giao dịch tiếp tục dùng `GET /api/admin/payments/statistics`.

### INT-07C — Số tiền phí ban đầu (DRAFT, TV3/TV5)

`FeeType.defaultAmount` đi cùng đơn vị. Với `m²` hoặc `m2`, `DefaultInitialFeeService` nhân đơn giá với diện tích hợp lệ và làm tròn VNĐ. Khi được nhập, `FeeCampaign.defaultAmount` là tổng tiền cố định mỗi hóa đơn và được ưu tiên. Form giữ trống tổng tiền của đợt nếu loại phí tính theo diện tích để tránh dùng đơn giá trên mỗi m² làm tổng tiền.
