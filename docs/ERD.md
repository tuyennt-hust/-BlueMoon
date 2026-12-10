# ERD BlueMoon

**Trạng thái:** Mô hình nghiệp vụ nền đã được nhóm duyệt. Phần lịch sử đại diện theo timestamp và liên kết `previousMembershipId` được bổ sung theo review PR #3 để nhóm rà soát; chi tiết schema/migration và API contract chưa được chốt. Cập nhật này không xác nhận schema MySQL đang chạy. API contract tiếp tục được quản lý riêng tại [API_CONTRACT.md](API_CONTRACT.md) bởi TV5.

## Mô hình nghiệp vụ đã thống nhất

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
erDiagram
    APARTMENT ||--o{ HOUSEHOLD : "các giai đoạn hộ"
    HOUSEHOLD ||--|{ HOUSEHOLD_MEMBER : "thành viên theo thời gian"
    RESIDENT ||--o{ HOUSEHOLD_MEMBER : "lịch sử tham gia hộ"
    HOUSEHOLD ||--|{ HOUSEHOLD_REPRESENTATIVE_HISTORY : "lịch sử đại diện"
    RESIDENT ||--o{ HOUSEHOLD_REPRESENTATIVE_HISTORY : "các nhiệm kỳ đại diện"
    HOUSEHOLD ||--o{ HOUSEHOLD_HEAD_CHANGE_REQUEST : "yêu cầu đổi đại diện"
    RESIDENT ||--o{ HOUSEHOLD_HEAD_CHANGE_REQUEST : "người yêu cầu"
    HOUSEHOLD_HEAD_CHANGE_REQUEST o|--o| HOUSEHOLD_REPRESENTATIVE_HISTORY : "yêu cầu được duyệt"
    USER ||--o| RESIDENT : "tài khoản cư dân"
    HOUSEHOLD ||--o{ BILL : "hóa đơn phát sinh trong kỳ hộ"
    RESIDENT o|--o{ BILL : "đại diện tại thời điểm phát hành"
    BILL ||--o{ PAYMENT_TRANSACTION : "giao dịch thanh toán"
```

`PAYMENT_TRANSACTION` biểu diễn quan hệ nghiệp vụ để nhóm thống nhất hướng tham chiếu; cấu trúc bảng và tên trường chi tiết cần đối chiếu module thanh toán của TV4 trước khi triển khai.

| Thực thể | Thuộc tính/quan hệ chính | Quy tắc |
|---|---|---|
| `Apartment` | `id`, `apartmentNumber` | `id` là định danh ổn định; số căn hộ là mã hiển thị duy nhất và có thể đổi. Không xóa căn hộ đã có lịch sử liên kết. Chưa quản lý chủ sở hữu trong phạm vi hiện tại. |
| `Resident` | `id`, hồ sơ cư dân | Một cư dân có tối đa một lần cư trú đang hiệu lực tại một thời điểm. Tài khoản cư dân đăng ký và xác minh OTP trước khi admin liên kết. |
| `User` | `id`, liên kết tới `Resident` | Mô hình nghiệp vụ thống nhất mỗi tài khoản cư dân gắn với một hồ sơ cư dân; ràng buộc DB và chi tiết xác thực thuộc phần TV1 cần kiểm tra khi triển khai. |
| `Household` | `id`, `apartmentId`, `startDate`, `endDate`, `occupancyType`, `initialFeeStatus` | Một căn hộ có tối đa một hộ đang hoạt động tại một thời điểm. Mỗi giai đoạn hộ gắn với một căn hộ. Khi hộ chuyển căn, tạo hồ sơ hộ mới và giữ hồ sơ cũ. Trạng thái hoạt động được suy ra từ ngày hiệu lực; không cần trường trạng thái hoạt động riêng. `occupancyType` là `OWNER_OCCUPIED` hoặc `RENTAL` (dữ liệu legacy `null` không tự suy diễn). `initialFeeStatus` (`PENDING`, `COMPLETED`, `NEEDS_REVIEW`, ánh xạ `VARCHAR(20)` ở JPA, nullable cho bản ghi legacy) phản ánh trạng thái tổng hợp các khoản phí ban đầu theo quyết định `INT-06B.1`. |
| `HouseholdMember` | `id`, `householdId`, `residentId`, `previousMembershipId` (tùy chọn), `startDate`, `endDate`, `residenceType`, `presenceStatus`, `householdRole` | Lưu lịch sử thành viên. `previousMembershipId` nối lần cư trú mới với lần trước trong một lần chuyển căn, để hủy đúng lịch và khôi phục đúng khoảng ngày. `householdRole` phản ánh vai trò hiện tại trên bản ghi; lịch sử vai trò được lưu riêng. Loại cư trú tách khỏi tình trạng hiện diện. Ngày bắt đầu/kết thúc chỉ lưu ngày. Một cư dân không có hai liên kết hộ đang hiệu lực cùng lúc. |
| `HouseholdHeadChangeRequest` | `id`, `householdId`, `requestedByResidentId`, `status`, `requestedDate`, `reviewedDate`, `reviewedByUsername` | Lưu yêu cầu đổi đại diện và thông tin truy vết người/ngày xử lý. Mỗi hộ tối đa một yêu cầu `PENDING`; admin duyệt hoặc từ chối. |
| `HouseholdRepresentativeHistory` | `id`, `householdId`, `residentId`, `headChangeRequestId` (tùy chọn), `effectiveFrom`, `effectiveTo` (tùy chọn) | Mỗi bản ghi là một nhiệm kỳ đại diện. Thời điểm hiệu lực lưu `LocalDateTime`; khoảng thời gian dùng dạng nửa mở `[effectiveFrom, effectiveTo)`. Yêu cầu chỉ liên kết khi được duyệt. |
| `Bill` | `id`, `householdId`, `representativeResidentIdAtIssue` (snapshot), `apartmentNumber` (snapshot), dữ liệu hóa đơn hiện có | Gắn hóa đơn với hộ và đại diện tại thời điểm phát hành để bảo toàn lịch sử. Chỉ đại diện của kỳ đó xem/thanh toán; đại diện cũ giữ quyền với hóa đơn chưa thanh toán đến khi hoàn tất, rồi tài khoản chuyển sang vô hiệu hóa. Không chuyển hóa đơn cũ sang hộ mới. |
| `PaymentTransaction` | Tham chiếu hóa đơn và dữ liệu giao dịch theo module thanh toán | Lưu lịch sử giao dịch; chi tiết khóa, trạng thái và chống trùng do TV4 xác nhận khi cập nhật mô hình vật lý/API. |

## Quy tắc thời gian và hộ gia đình

- Một hộ có một chủ hộ/đại diện đang hoạt động; chủ hộ là một vai trò trong hộ, không phải role đăng nhập. Mỗi hộ đang có cư dân có đúng một đại diện.
- Admin chọn hình thức ở `OWNER_OCCUPIED`/`RENTAL` khi tạo hộ; trường này độc lập với `ResidenceType` (thường trú/tạm trú). Payload cũ thiếu trường mặc định `OWNER_OCCUPIED` để tương thích. Phí thuê chỉ áp dụng khi hộ được xác nhận `RENTAL`.
- Thành viên muốn làm chủ hộ tự gửi yêu cầu; admin duyệt hoặc từ chối. Việc duyệt có hiệu lực ngay lúc xử lý. Nếu chủ hộ chuyển đi, việc đổi đại diện vẫn cần admin duyệt.
- `household_role` trên bản ghi thành viên phản ánh vai trò hiện hành; `HouseholdRepresentativeHistory` lưu lịch sử từng nhiệm kỳ theo thời điểm để không bị ghi đè. Khi hộ còn cư dân, đại diện phải có thời gian cư trú đủ bao phủ thời gian cư trú của các thành viên còn lại; yêu cầu đổi sang người có ngày rời đi sớm hơn bị từ chối.
- Chỉ có tối đa một yêu cầu đổi đại diện `PENDING` mỗi hộ. Service tuần tự hóa tạo và xử lý yêu cầu bằng khóa hộ gia đình; xử lý duyệt/từ chối cùng một yêu cầu chỉ thành công một lần.
- Thành viên mới tự đăng ký, xác minh OTP; admin liên kết thành viên vào hộ. Thành viên tự chuyển vào căn hộ đang có hộ thì tham gia hộ hiện hữu. Nếu căn hộ trống hoặc chỉ còn hồ sơ hộ đã kết thúc, tạo hộ mới.
- Khi cả hộ chuyển đi, tạo hộ mới ở căn hộ đích; hồ sơ cũ được giữ. Khi một thành viên chuyển riêng, chỉ kết thúc lịch sử thành viên đó nếu các thành viên khác vẫn ở lại.
- Hộ bắt đầu vào ngày cư trú hiệu lực của thành viên đầu tiên. Khi thành viên cuối cùng rời đi, ngày kết thúc hộ bằng ngày kết thúc cư trú của người đó. Ngày bắt đầu không được sau ngày kết thúc; khoảng thời gian thành viên phải nằm trong khoảng thời gian hộ.
- Cho phép nhập ngày quá khứ hoặc tương lai. Quan hệ tương lai chưa có hiệu lực trước ngày bắt đầu. Khi lập lịch chuyển căn, lần cư trú cũ kết thúc vào ngày trước ngày bắt đầu mới; hủy lịch tương lai thì cư trú hiện tại tiếp tục.
- Tạm vắng không kết thúc cư trú. Tạm trú không bắt buộc ngày hết hạn. Admin quản lý loại cư trú và tình trạng hiện diện; tạm vắng không tự làm thay đổi quyền của đại diện hoặc khoản phí.
- Không xóa dây chuyền dữ liệu lịch sử. Chỉ cho xóa căn hộ chưa từng có liên kết với hộ, cư dân hoặc hóa đơn.

## Liên kết hóa đơn và quyền theo thời kỳ

- Hóa đơn phát sinh trong thời kỳ hộ nào thì thuộc hộ đó; chuyển cư dân hoặc đổi đại diện không chuyển hóa đơn lịch sử sang hộ mới.
- Chỉ đại diện của hộ trong thời kỳ liên quan xem và thanh toán hóa đơn. Đại diện cũ còn quyền với hóa đơn chưa thanh toán thuộc thời kỳ mình đại diện; sau khi thanh toán hoàn tất thì không cần tiếp tục xem hóa đơn đó.
- Khi đổi số căn hộ, hóa đơn cũ vẫn hiển thị số căn đã lưu tại thời điểm phát hành.
- Quy tắc này là quyết định nghiệp vụ nhóm; quyền truy cập/API và cách lưu snapshot phải được phản ánh bởi chủ sở hữu các module trước khi triển khai.

## Quan sát về mã hiện tại (đọc tĩnh)

| Thành phần hiện tại | Quan sát | Khoảng cách với mô hình đã duyệt |
|---|---|---|
| `User` / `users` | Có `id`, `residentId`; liên kết cư dân hiện được thể hiện logic. | Cần TV1 xác minh khóa ngoại, uniqueness và luồng OTP/liên kết admin. |
| `Resident` / `residents` | Có `apartmentNumbers`, lưu qua `resident_apartment_numbers`; entity `HouseholdMember` mới bổ sung quan hệ lịch sử theo ngày. | Liên kết cũ và mới hiện cùng tồn tại; chưa có đồng bộ/chuyển dữ liệu giữa chúng. |
| `Apartment` / `apartments` | Có `id`, `apartmentNumber`; `residentIds`/`billIds` qua collection tables; entity `Household` mới bổ sung giai đoạn hộ. | Liên kết cũ và mới hiện cùng tồn tại; cần TV1/TV3/TV4/TV5 thống nhất cách chuyển consumer/dữ liệu trước khi bỏ liên kết cũ. |
| `Household` / `households` và `HouseholdMember` / `household_members` | Entity JPA lưu căn hộ theo giai đoạn, `occupancyType`, `initialFeeStatus` (`PENDING`, `COMPLETED`, `NEEDS_REVIEW`, `VARCHAR(20)`) và thành viên theo ngày. | Nếu schema MySQL thử trước đó tạo `households.initial_fee_status` dưới dạng `ENUM('PENDING','COMPLETED')`, cần đối chiếu/chuyển sang `VARCHAR(20)` trước khi ghi `NEEDS_REVIEW`; không tự chạy DDL trên `bluemoon_db`. |
| `FeeType` / `fee_types`, `FeeCampaign` / `fee_campaigns`, `PendingInitialFeeRequest` / `pending_initial_fee_requests` | Lưu danh mục loại phí, đợt/kỳ thu và hàng đợi phí ban đầu theo hộ (`WAITING_FOR_PERIOD`, `COMPLETED`, `NEEDS_REVIEW`, `SKIPPED`), đồng bộ lại `Household.initialFeeStatus` sau khi retry theo `INT-06B.1`. | Gói migration DRAFT của phần hóa đơn/danh mục phí đã được TV5 nghiệm thu tại `b653a60` (chưa thực thi trên DB phát triển). |
| `HouseholdHeadChangeRequest` / `household_head_change_requests` | Entity JPA mới lưu yêu cầu, trạng thái, ngày xử lý và tên admin xử lý. | Quy tắc một yêu cầu chờ mỗi hộ được kiểm tra ở service; chưa có ràng buộc DB chống tranh chấp đồng thời hoặc kiểm chứng chạy. |
| `HouseholdRepresentativeHistory` / `household_representative_history` | Entity JPA mới lưu đại diện và khoảng thời gian hiệu lực theo timestamp. | Dữ liệu lịch sử cũ chưa có nhiệm kỳ đại diện; cần kế hoạch chuyển đổi trước khi áp dụng schema trên DB đã có dữ liệu. |
| `Bill` / `bills` | Có `apartmentNumber` và dữ liệu hóa đơn/thanh toán. Branch PR #3 bổ sung `householdId` và `representativeResidentIdAtIssue` cho hóa đơn mới khi xác định được hộ và lịch sử đại diện tại thời điểm phát hành. | Chưa kiểm tra schema MySQL. Hóa đơn cũ không được backfill nếu thiếu căn cứ; TV3/TV4 cần xác nhận luồng lập hóa đơn và TV5 rà migration/API. |
| `ApartmentFeeUnit` | Lưu bộ đơn giá được service sử dụng. | Giữ cách tính phí hiện tại đến khi TV3 xác nhận thay đổi nghiệp vụ liên quan. |
| `Notification`, `ManualNotification` | Có dữ liệu thông báo và người nhận. | Cần kiểm tra quan hệ người nhận khi cập nhật schema vật lý. |

Mô hình hiện có được quan sát qua mã/JPA, không khẳng định schema MySQL thực tế. Cần rà migration, khóa ngoại, index và dữ liệu trước khi triển khai. Không thay đổi `ApartmentStatus`/nhánh phí `RENT` trong tài liệu này.

## Phân công phối hợp khi triển khai

| Thành viên | Phần liên quan |
|---|---|
| TV1 | Liên kết `User–Resident`, OTP, phân quyền hồ sơ/hóa đơn và tài khoản khi chuyển đi. |
| TV2 | `Apartment`, `Resident`, `Household`, `HouseholdMember`, quy tắc lịch sử cư trú và validation. |
| TV3 | Hóa đơn, kỳ/loại phí, cách gắn hộ và ảnh hưởng của tạm vắng tới phí. |
| TV4 | Thanh toán, giao dịch, trạng thái hoàn tất và tham chiếu hóa đơn lịch sử. |
| TV5 | API contract, migration/tích hợp, tài liệu và ca kiểm thử. |

Việc nhóm duyệt mô hình nghiệp vụ không tự động cho phép sửa module `SHARED` hoặc chốt chi tiết API thay chủ sở hữu. Kiểm tra [quyền phụ trách file](FILE_OWNERSHIP.md), [API contract](API_CONTRACT.md), [yêu cầu](REQUIREMENTS.md) và [kế hoạch kiểm thử](TEST_PLAN.md) trước khi triển khai.
