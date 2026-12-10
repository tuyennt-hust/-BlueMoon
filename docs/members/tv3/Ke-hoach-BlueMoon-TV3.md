# Kế hoạch chạy BlueMoon và phát triển nghiệp vụ hóa đơn

**Thành (TV3) · Nhánh `feature/tv3-billing` · 08/12/2026**

Mục tiêu V1 và tiêu chí nghiệm thu nằm ở [mục 6](#6-kế-hoạch-triển-khai-v1-của-tv3). Mốc kiểm tra môi trường: đăng nhập bằng tài khoản quản trị local, mở **Bill Management**, lọc hóa đơn và thấy API trả về thành công. Chưa cần viết code để đạt mốc này.

## 1. Chuẩn bị máy Windows

Kế hoạch TV3 dùng cấu hình và tài liệu nhóm trên `origin/main` tại commit `edc458c` làm chuẩn. Đã xác nhận Java và javac 17, Node.js, npm, Docker Compose và Docker Engine hoạt động. Nếu đã cài công cụ nào, kiểm tra phiên bản trước khi cài lại.

| Công cụ | Cách cài | Dùng cho |
|---|---|---|
| [Temurin JDK 17](https://adoptium.net/temurin/releases/?version=17) | Chọn Windows, JDK 17 (không phải JRE), bộ cài MSI đúng kiến trúc máy. Bật PATH và JAVA_HOME nếu trình cài có tùy chọn. | Backend Java |
| [Node.js và npm](https://nodejs.org/en/download) | Dùng phiên bản nhóm đang chạy ổn; nếu chưa chốt, chọn bản LTS cho Windows. npm đi kèm Node.js. | Frontend React |
| [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/) | Cài cho Windows với WSL 2. Mở Docker Desktop và đợi engine khởi động. Nếu báo lỗi WSL, xem `wsl --status` và làm theo hướng dẫn của Docker. | MySQL local |

Không cần cài riêng Maven, MySQL Server hay npm. Repo có Maven Wrapper và cấu hình Docker Compose. Chưa cần SMTP để thử hóa đơn bằng tài khoản admin.

Đóng và mở lại VS Code, chọn **Terminal → New Terminal → PowerShell**. Chạy:

```powershell
java -version
javac -version
node -v
npm.cmd -v
docker compose version
docker info --format '{{.ServerVersion}}'
```

**Kiểm tra:** Java và javac cùng báo 17; Node, npm và Compose in được phiên bản; lệnh cuối kết nối được Docker Engine. Lần chạy đầu cần mạng để tải image và thư viện.

## 2. Terminal 1 — MySQL riêng của TV3 trên cổng 3307

```powershell
cd 'D:\ktpm\-BlueMoon\mysql'
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

Theo [cấu hình MySQL của dự án](../../../mysql/docker-compose.yml), dùng image `mysql:8.4.13.1`, dùng database `bluemoon_db`. Trên máy Thành, [override local](../../../mysql/.env.tv3.compose.yaml) thay cổng mặc định bằng `127.0.0.1:3307:3306` và dùng volume riêng `bluemoon-tv3_db`. MySQL80 của Windows giữ cổng 3306; không dùng thư mục dữ liệu cũ.

Lần đầu, đặt `MYSQL_ROOT_PASSWORD` thành mật khẩu local riêng, lưu rồi đóng Notepad. Nếu DB đã khởi tạo, dùng mật khẩu hiện có: đổi file môi trường không tự đổi mật khẩu trong DB. Không đưa mật khẩu hoặc file môi trường lên Git.

```powershell
$composeTV3 = @('-f', 'docker-compose.yml', '-f', '.env.tv3.compose.yaml')
docker compose @composeTV3 up -d --no-recreate
docker compose @composeTV3 ps
docker compose @composeTV3 exec mysql mysql -u root -p -D bluemoon_db -e "SELECT DATABASE();"
```

Nhập mật khẩu khi được hỏi. **Đạt khi** truy vấn trả về `bluemoon_db`. Nếu container vừa lên nhưng DB chưa sẵn sàng, xem `docker compose @composeTV3 logs --tail 30 mysql` rồi thử lại.

## 3. Terminal 2 — Backend trên cổng 9090

Mở terminal mới bằng nút **+**. Nhập đúng mật khẩu MySQL ở bước 2. Các biến dưới đây chỉ có hiệu lực trong terminal này.

```powershell
cd 'D:\ktpm\-BlueMoon\Backend'
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3307/bluemoon_db'
$env:DB_USERNAME = 'root'
$dbCredential = Get-Credential -UserName root -Message 'Nhập mật khẩu MySQL local'
$env:DB_PASSWORD = $dbCredential.GetNetworkCredential().Password

$jwtBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($jwtBytes)
$rng.Dispose()
$env:APP_JWT_SECRET = [Convert]::ToBase64String($jwtBytes)

.\mvnw.cmd -v
.\mvnw.cmd spring-boot:run
```

**Đạt khi** Maven dùng Java 17 và log xác nhận Spring Boot đã khởi động trên cổng 9090. Giữ terminal mở. Nếu có lỗi xác thực MySQL, đối chiếu bằng truy vấn ở bước 2 trước khi sửa bất kỳ cấu hình nào. Nếu tạo khóa JWT mới, đăng nhập lại ở frontend.

## 4. Terminal 3 — Frontend trên cổng 3000

```powershell
cd 'D:\ktpm\-BlueMoon\FrontEnd'
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
npm.cmd ci
```

Sau khi cài thành công, chạy `npm.cmd start`. Dùng `npm ci` vì repo có lockfile. Giữ `REACT_APP_API_BASE_URL=http://localhost:9090`, không thêm `/api` vào cuối.

**Đạt khi** mở được [http://localhost:3000](http://localhost:3000). Nếu React đề nghị dùng 3001, kiểm tra ứng dụng nào đang chiếm 3000 trước: cấu hình CORS của backend cho phép frontend local tại 3000.

## 5. Xác nhận luồng hóa đơn

1. Đăng nhập bằng tài khoản admin của môi trường local. Với DB mới, backend có bước khởi tạo tài khoản quản trị nếu chưa có.
2. Mở **Bill Management**. Nhấn **F12 → Network → Fetch/XHR**, tải lại trang và thử bộ lọc theo căn hộ hoặc trạng thái.
3. Kiểm tra request danh sách/lọc. HTTP 200 với danh sách rỗng là hợp lệ trên DB mới. Nếu 401/403, kiểm tra đăng nhập và quyền; nếu connection refused, kiểm tra Terminal 2.
4. Kiểm tra trạng thái repo: `git -C 'D:\ktpm\-BlueMoon' status --short --branch`. Nếu lockfile hoặc file được theo dõi thay đổi ngoài dự kiến, xem diff; không tự commit.

**Ngày làm việc tiếp theo:** mở Docker Desktop → khai báo lại `$composeTV3` như bước 2 trong terminal MySQL rồi chạy `docker compose @composeTV3 up -d --no-recreate` → đặt lại biến backend nếu dùng terminal mới và chạy Maven Wrapper → chạy `npm.cmd start` trong frontend. Không sao chép lại cấu hình hay cài lại dependency mỗi ngày. Khi nghỉ, nhấn Ctrl+C ở frontend và backend, rồi dùng `docker compose @composeTV3 stop` trong terminal MySQL để giữ dữ liệu.

## 6. Kế hoạch triển khai V1 của TV3

Nhánh TV3 đã tích hợp PR #3 tại `df55c67` và PR #6 từ main (`edc458c`) tại `4170b2b`. PR #6 cập nhật contract DRAFT, tiêu chí T06, cấu hình MySQL dành riêng cho test và bỏ dependency frontend sharp; không thêm API tạo lô. Dùng mô hình hộ và các trường snapshot hiện có làm nền. Theo phản hồi INT-06 của TV5, V1 gồm quản lý, dịch vụ, thuê cho RENTAL, đóng góp và gửi xe (ô tô 1.200.000 đồng/xe/tháng). Chỉ đưa điện/nước sang V2 nếu nhóm xác nhận yêu cầu chỉ số tiêu thụ. Mục V2 trong contract chung cần TV5 đối chiếu.

| Thứ tự | Việc triển khai | Tiêu chí nghiệm thu |
|---|---|---|
| 1 · Loại khoản thu và đợt thu | Quản trị viên quản lý danh mục loại phí và mở đợt cho kỳ thu, xác định hạn nộp và khoản áp dụng. Phân biệt phí bắt buộc với đóng góp tự nguyện. | Trong cùng kỳ, phí bắt buộc được lập cho hộ thuộc diện thu; hộ không tham gia đóng góp không bị ghi nợ khoản tự nguyện. |
| 2 · Phát hành theo Household | Lập hóa đơn cho hộ theo loại phí và kỳ thu. Lưu householdId, đại diện và số căn tại lúc phát hành; khi xem hóa đơn cũ, đọc snapshot thay vì thông tin cư trú hiện tại. | Đổi đại diện hoặc chuyển căn sau phát hành không làm đổi đại diện, số căn trên hóa đơn cũ. |
| 3 · Chống trùng | Tạo tay, tạo lô và tự sinh dùng cùng khóa: apartmentId + period + feeCode cho phí bắt buộc; không dùng householdId làm khóa chính của khoản bắt buộc. Đóng góp phân biệt theo đợt và chỉ lập cho hộ tham gia. | Hai admin chạy đồng thời không tạo trùng. Lô đã tạo 80/100: chạy lại báo 20 mới, 80 đã có, 0 lỗi; giữ nguyên 80 hóa đơn cũ. Lỗi từng mục ghi căn/hộ và lý do. |
| 4 · Interface cho Vũ (TV2) | DRAFT: `ensureInitialFees(householdId, effectiveFrom)` chỉ gọi khi lịch hợp lệ đã đến hạn; TV2 đọc lại lịch để bỏ lịch hủy hoặc dời. Nhập lùi ngày gọi ngay với ngày hiệu lực gốc. Thêm thành viên không kích hoạt. | Đề xuất TV3, chưa chốt T06-04: phí quản lý không chia ngày; chọn hộ ở đầu kỳ, nếu căn trống thì chọn hộ đầu tiên vào trong kỳ. A ở ngày 1/6, rời 12/6, B vào 13/6: chỉ A chịu phí tháng 6. Tạm vắng không làm đổi phí hộ. |
| 5 · Thanh toán với Phúc (TV4) | Thống nhất trạng thái hóa đơn, ai được xác nhận tiền mặt và khi nào giao dịch SePay được coi là hợp lệ. Hai đường xác nhận phải ghi nhận đúng nguồn và dùng chung quy tắc chuyển trạng thái. | Thử tiền mặt, SePay đúng/sai số tiền, thông báo lặp và SePay đến sau xác nhận tiền mặt: hóa đơn chỉ được tất toán và tính vào tổng thu một lần. |

**Phối hợp BILL-01 (08/12/2026, theo [phản hồi TV2](https://docs.google.com/document/d/19jXlAxwwNr1mbCq6Mp44ghAi_sMnBpGbTTlDBy-F4eg/edit?tab=t.lnftuvi92n9a)):** Phí thuê chỉ áp dụng cho `RENTAL`; phí quản lý và dịch vụ áp dụng cho cả `OWNER_OCCUPIED` và `RENTAL`. Không suy đoán loại cư trú khi chưa có dữ liệu. TV3 đề xuất trả kết quả theo từng khoản: `WAITING_FOR_PERIOD` giữ yêu cầu để thử lại đúng kỳ, không chặn ghi nhận cư trú; `NEEDS_REVIEW` chuyển admin khi lập bù cho hộ cũ thiếu đại diện phù hợp; `CREATED` và `ALREADY_EXISTS` không yêu cầu tạo lại. Đây không phải trạng thái thanh toán của hóa đơn. TV2/TV3 cần xác nhận nơi lưu yêu cầu chờ và cơ chế thử lại; TV5 đối chiếu contract và T06. BILL-02 tiếp tục phối hợp TV4 về thanh toán và TV1 về quyền. Interface, API và ERD vẫn **DRAFT**; các ca trên chưa chạy.

### Quyết định của TV3 — 1A đến 5A (08/12)

Các lựa chọn sau thay thế các đề xuất trước đó trong mục 6. Đây là câu trả lời của TV3 cho TV2, không phải phê duyệt migration, endpoint hoặc kết quả nghiệm thu của TV5.

1. Bàn giao chữ ký Java và kết quả theo từng khoản. Ví dụ: với hộ 42 vào ngày 13/6, TV2 gọi ensureInitialFees(42L, LocalDate.of(2026, 6, 13)) khi lịch còn hiệu lực. Lịch nhập lùi dùng ngày gốc; lịch dời/hủy phải đọc lại. Hiện có interface, chưa có bean phát hành để inject vào tác vụ TV2.
2. Phí quản lý chọn hộ đầu kỳ hoặc hộ đầu tiên vào trong kỳ; không chia ngày, không xét tạm vắng. Tiền thuê chỉ cho RENTAL theo thỏa thuận, không đủ căn cứ thì đối soát riêng khoản thuê.
3. TV3 lưu yêu cầu chờ và tự retry khi mở kỳ; TV2 không retry vì WAITING_FOR_PERIOD. Lập bù theo hộ gốc. Không xác định được người chịu phí thì NEEDS_REVIEW, không gán cho hộ mới.
4. Ba đường tạo dùng cùng unique constraint trong DB theo căn/kỳ/mã phí; đóng góp theo hộ/đợt và chỉ cho hộ tham gia. Nếu trùng, không sửa bill cũ.
5. API đồng bộ trả created/alreadyExists/failed và lỗi từng mục. TV5 nghiệm thu lô 80/100, retry tạo 20, hai admin chạy đồng thời; UI khớp API.

### Phần việc tiếp theo của Thành sau PR #6

| Ưu tiên | TV3 bàn giao | Điều kiện để đánh dấu đạt |
|---|---|---|
| 1 · T05 — kiểm lại CRUD đang sửa | Chạy lại hai ca CRUD local cùng suite đã merge theo [hướng dẫn profile test](../../TEST_PLAN.md). Dùng đúng 127.0.0.1:3306/bluemoon_test, tài khoản bluemoon_tester và ba biến TEST_DB_*; không dùng DB chạy app ở cổng 3307. | Ghi kết quả mới cho nhánh TV3. Con số 27/27 của TV5 và 29/29 trước merge không thay cho lần chạy này. |
| 2 · BILL-01 — chốt đầu vào | Thành soạn bảng mã phí, đơn giá, kỳ, hạn và ví dụ request/response tạo lô; Vũ xác nhận nguồn căn/hộ theo ngày hiệu lực. DTO occupancyType mới chỉ được mô tả trên nhánh TV2, không giả định main đã có. | TV2–TV3 ghi quyết định cho T06-04, thuê giữa kỳ, lập bù và dữ liệu lịch sử thiếu loại hộ; TV5 đối chiếu [contract DRAFT](../../API_CONTRACT.md). |
| 3 · BILL-02 — lập lô và nghiệm thu | Sau khi thống nhất contract/schema, triển khai khóa DB cho phí bắt buộc theo căn, trả số mới/đã có/lỗi và hiển thị đúng trên UI. TV3 chuẩn bị khoản thu giả; TV2 cung cấp lịch cư trú giả; TV5 nghiệm thu. | Chạy riêng từng ca T06-01…07 trong [kế hoạch kiểm thử](../../TEST_PLAN.md); chưa có bằng chứng chạy T06. |

**Bộ dữ liệu TV3 đề xuất:** một kỳ giả, mã phí quản lý QL, 100 căn. T06-01/03: lập trước 80 bill, lưu ID/tiền/hạn/trạng thái, retry rồi đối chiếu 80 bill cũ và 20 bill mới. T06-02: cho hai admin gửi cùng lô trên dữ liệu mới. T06-04: dùng hai hộ kế tiếp cùng căn, chưa đặt kỳ vọng về người trả cho tới khi TV2–TV3 chốt. T06-05/06: hai đợt đóng góp cùng tháng, một hộ tham gia cả hai và một hộ không tham gia. T06-07: lô gồm một khóa mới, một khóa đã có, một mục lỗi; kỳ vọng API và UI cùng báo 1/1/1.

### Bàn giao INT-06 cho TV5 — DRAFT

[Câu 4, 5, 6, 11 của TV3 và lưu ý Scheduler trong phản hồi TV5](https://docs.google.com/document/d/19jXlAxwwNr1mbCq6Mp44ghAi_sMnBpGbTTlDBy-F4eg/edit?tab=t.oou0t82lz4yh). TV3 cung cấp đặc tả endpoint, request, response, quy tắc nghiệp vụ và mã lỗi theo triển khai hiện tại để TV5 tổng hợp vào `docs/API_CONTRACT.md` (chưa đồng nghĩa đã nghiệm thu).

| Nhóm | Endpoint / Contract | Request / Đầu vào | Response & Mã lỗi | Quy tắc nghiệp vụ & Trạng thái |
|---|---|---|---|---|
| 1. Loại khoản thu | `GET/POST /api/admin/fee-types`, `GET/PUT /api/admin/fee-types/{id}` (ADMIN, **DRAFT chờ TV5 duyệt schema**) | `feeCode` (`[A-Z0-9_-]{1,32}`), `name`, `unit`, `defaultAmount` (VNĐ nguyên dương, tùy chọn), `mandatory` (`true`/`false`), `active`, `description`; lọc theo `mandatory`, `activeOnly` | `200`/`201 FeeType`; `400` sai định dạng/số tiền; `409` trùng `feeCode`; `401/403` thiếu quyền | Đã triển khai (`FeeType`, `FeeTypeService`, `AdminFeeTypeController`, unique `uq_fee_type_code`). Vẫn giữ đơn giá ô tô mặc định `1.200.000 VNĐ/xe/tháng` trong `ApartmentFeeUnitService` khi DB chưa có bản ghi. |
| 2. Đợt/kỳ thu | `GET/POST /api/admin/fee-campaigns`, `GET /api/admin/fee-campaigns/{id}`, `POST /api/admin/fee-campaigns/{id}/close`, `POST /api/admin/fee-campaigns/{id}/reopen`, `GET /api/admin/fee-campaigns/pending-initial-fees` (ADMIN, **DRAFT chờ TV5 duyệt schema**) | `campaignCode` (`[A-Za-z0-9_-]{1,64}`), `name` (`<=160`), `feeCode` (bắt buộc khớp `FeeType` đang hoạt động), `period` (`YYYY-MM`), `dueDate`, `defaultAmount` (tùy chọn), `mandatory` (khớp `FeeType`), `description` (`<=255`); lọc theo `period`, `feeCode`, `status` (`OPEN`/`CLOSED`) | `201 {campaign, retriedPendingItems}` khi tạo; `200` khi đọc/đóng/mở lại; `400` payload sai/quá độ dài/lệch `FeeType`; `409` trùng `campaignCode`, đóng/mở lặp, lệch cờ `mandatory` khi `reopen` hoặc đã có đợt bắt buộc `OPEN` cùng kỳ/mã phí; `401/403` thiếu quyền | Đã triển khai (`FeeCampaign` gắn FK `fk_fee_campaign_fee_type` + unique `uq_fee_campaign_open_mandatory` + index `(billing_period, fee_code, status)`, `FeeCampaignService`, `AdminFeeCampaignController`). Khóa bi quan `FeeType`/`FeeCampaign` lọc `mandatory=true` chống đua đồng thời khi mở/mở lại đợt bắt buộc `OPEN` cùng kỳ/mã phí (không bị đợt tự nguyện cũ chặn oan) và chỉ kích hoạt retry phí định kỳ khi đợt có `mandatory=true`. |
| 3. Tạo tay | `POST /api/admin/bills` (ADMIN) | `apartmentNumber`, `billType`, `description`, `amount`, `dueDate` (`@Future`); `billingPeriod` (`YYYY-MM`) cho `FIXED_COST`/`SERVICE_COST`; `householdId`, `campaignId` (`[A-Za-z0-9_-]{1,64}`), `participationConfirmed=true` cho `CONTRIBUTION` | `200 "Bill added successfully"`; `409 "ALREADY_EXISTS"` nếu trùng khóa; `400` nếu thiếu/sai dữ liệu, hộ chưa tới ngày cư trú, đợt đóng góp không hợp lệ hoặc cần đối soát đại diện; `401/403` nếu thiếu quyền | Đã có mapping. Client cũ bỏ `billingPeriod` dùng tháng hiện tại. Khóa căn hộ qua `ApartmentService.lockApartmentByNumber` (TV2), chặn lập phí trước `household.startDate` (R13). Với `CONTRIBUTION`, kiểm tra `campaignId` tồn tại trong `fee_campaigns`, đang `OPEN` và thuộc loại tự nguyện (`mandatory=false`, `FeeType` liên kết đang `active` + `mandatory=false`, R14). Không ghi đè hóa đơn cũ khi trùng; không ghi công nợ bắt buộc cho hộ không tham gia đóng góp. |
| 4. Lô định kỳ | `POST /api/admin/bills/batch` (ADMIN) | `apartmentNumbers` (không rỗng), `period` (`YYYY-MM`), `billType` (`FIXED_COST` hoặc `SERVICE_COST`), `description`, `amount` (>0, VNĐ/căn), `dueDate` (`@Future`) | `200 {created, alreadyExists, failed, errors: [{apartmentNumber, reason}]}`; `400` nếu payload sai hoặc loại phí không phải QL/DV; `401/403` nếu thiếu quyền | Đã có mapping + UI (`PeriodBatchForm`). Trim số căn, báo riêng từng mục rỗng/lỗi mà không rollback các căn đã commit. Bảo đảm chống trùng bằng khóa bi quan + unique DB. |
| 5. Theo hộ/căn | `GET /api/admin/bills` (ADMIN) | Query tùy chọn: `householdId`, `apartmentNumber` | `200 List<Bill>`; `401/403` nếu thiếu quyền | Đã có mapping. Lọc theo snapshot đã phát hành (`householdId`, `apartmentNumber`); truyền cả hai lấy giao. Không suy công nợ hộ cũ theo cư dân hiện tại. |
| 6. Chi tiết/trạng thái | `GET /api/admin/bills/{id}` (ADMIN); `PUT /api/admin/bills/edit/{id}`; `DELETE /api/admin/bills/{id}`; `DELETE /api/bills/{id}`; `POST /api/admin/bills/{id}/cancel` | `id` trên đường dẫn; body `BillDTO` khi sửa (số tiền VNĐ nguyên dương) | `200 Bill` hoặc `404` khi đọc; `400` khi số tiền lẻ/âm, đổi `apartmentNumber`, hoặc đổi `billType` của bill có `feeCode`/`campaignId`; `409` nếu hóa đơn đã `PAID`, `CANCELLED` hoặc đã có giao dịch; `200 Bill (status=CANCELLED)` khi hủy hợp lệ; `204`/`200` khi xóa hợp lệ | Đã có mapping. `BillStatus` gồm `UNPAID`, `PAID`, `CANCELLED` (chỉ hủy khi chưa `PAID` và chưa có giao dịch thành công; thống kê Tổng phải thu loại `CANCELLED`). Xóa hóa đơn đồng bộ gỡ `billId` khỏi căn hộ. DTO lọc ở `BillAPIController` trả kèm `householdId`, `representativeResidentIdAtIssue`, `billingPeriod`, `feeCode`, `campaignId`, `paymentReferenceCode`, `transactionId`, `paymentMethod`. |
| 7. Tích hợp TV2 | `InitialFeeService.ensureInitialFees(householdId, effectiveFrom)` (`DefaultInitialFeeService`), hook tùy chọn `HouseholdOccupancyLookup` | `householdId`, `effectiveFrom` (`LocalDate` gốc) | `InitialFeeResult(items: [{feeCode, status, billId, reason}])` (`CREATED`, `ALREADY_EXISTS` luôn có `billId`, `WAITING_FOR_PERIOD`, `NEEDS_REVIEW`, `NOT_APPLICABLE`) | Đã có bean `DefaultInitialFeeService` dùng `Clock` quy đổi về `Asia/Ho_Chi_Minh`, bảng chờ `PendingInitialFeeRequest` (unique + index), đọc trực tiếp `Household.occupancyType` của TV2 (hoặc `HouseholdOccupancyLookup`), kiểm tra ngày hiệu lực thực tế `[household.startDate, household.endDate]`, suy kỳ từ `household.startDate` và giữ `WAITING_FOR_PERIOD` khi `household.startDate > today` ở cả `ensureInitialFees` lẫn `retryPendingForPeriod` để không lập phí trước ngày cư trú (R13). Hóa đơn hiện có ở trạng thái `CANCELLED` chuyển sang `NEEDS_REVIEW`, không đánh dấu `COMPLETED` và không tự phát hành lại (R12). Chỉ chọn đợt `OPEN` có `mandatory=true` khi phát hành `QL`/`DV`, nguồn đơn giá `QL` ưu tiên `FeeCampaign`/`FeeType` rồi fallback `7.000 VNĐ/m²` (không dùng giá thuê `getApartmentPricePerM2()`), tách đánh giá đối soát `THUE` (`RENTAL` → `NEEDS_REVIEW`) độc lập với chọn hộ chịu `QL`/`DV`, và retry tách hộ hủy/dời lịch (`SKIPPED`/`NOT_APPLICABLE`) khỏi hộ thiếu căn hộ (`NEEDS_REVIEW`). `sendPaymentReminders`, `sendBillNotification` và `sendPaymentConfirmation` bỏ hẳn fallback về cư dân hiện tại và kiểm tra `Resident` tồn tại trước khi tạo thông báo (R15); chưa bật `@EnableScheduling`. |
| 8. Tích hợp TV4 | `BillService.settleBill(billId, paymentMethod, transactionId, actor)`; `POST /api/admin/bills/{id}/confirm-payment`, `POST /api/bills/{id}/mark-paid` (ADMIN); TV4 đề xuất `POST /api/admin/payments/bills/{billId}/cash`; hook `BillTransactionLookup` (`hasRecordedTransactions`, `hasSuccessfulTransaction`) | `id` hóa đơn; `PaymentMethod` (`CASH`/`SEPAY`), `transactionId`, `actor` | `200` khi chuyển `UNPAID` → `PAID` và lưu `paymentMethod`/`transactionId`; `409` nếu đã `PAID` hoặc `CANCELLED` (không ghi đè lần tất toán đầu); `401/403` nếu không phải ADMIN | Theo [phản hồi TV4 Câu 7–9](https://docs.google.com/document/d/19jXlAxwwNr1mbCq6Mp44ghAi_sMnBpGbTTlDBy-F4eg/edit?tab=t.vnjuwnuhmkw1) và [trả lời TV3 cho 5 câu hỏi TV4](https://docs.google.com/document/d/19jXlAxwwNr1mbCq6Mp44ghAi_sMnBpGbTTlDBy-F4eg/edit?tab=t.rb54zst5p8zk): giữ `Bill.amount` kiểu `Double` (đầu vào chuẩn hóa VNĐ nguyên dương, TV4 dùng `Math.round`); thêm `Bill.paymentMethod` nullable (`payment_method`); chặn sửa/xóa/tất toán lặp với `409`; mở `BillTransactionLookup` cho bảng `payment_transactions` của TV4. Cần TV3–TV4–TV5 thống nhất gom đường tiền mặt khi tích hợp. |

**T06 và dữ liệu:** Chỉ dùng `bluemoon_test`, tuyệt đối không sửa/xóa dữ liệu `bluemoon_db`. TV2 cung cấp dữ liệu căn hộ, lịch sử chuyển hộ (hộ A ở đến 12/6, hộ B từ 13/6 cùng căn; cả `OWNER_OCCUPIED`, `RENTAL` và dữ liệu `occupancyType = null` lịch sử không suy diễn). TV3 chuẩn bị ca kiểm thử chống trùng (unique DB, lô 80→100 với số tiền đổi để phát hiện ghi đè, 2 admin đồng thời + mục lỗi, lọc snapshot & 409, hai đợt đóng góp T06-A/T06-B, và nhắc hạn không rò sang hộ mới) trong `HouseholdBillingIntegrationTests`. TV5 chuẩn hóa và nghiệm thu trên `bluemoon_test`.

**Schema & tích hợp (Migration DRAFT đã được TV5 nghiệm thu tại `b653a60`, chưa thực thi trên DB phát triển):** Thứ tự merge `TV2 (đã vào main tại 3b9c16e) → TV3 → tích hợp InitialFeeService → TV4`; giữ `BatchBillCreation.jsx` và `UtilityBillsCreation.jsx` ngoài route V1 (không xóa code legacy). Bill cũ giữ `NULL` ở `issue_apartment_id`, `billing_period`, `fee_code`, `campaign_id`, `payment_method`. Phần hỗ trợ Database Migration của TV5 đã hoàn thành và được nghiệm thu tại [DRAFT-bills-status-and-fee-catalog.sql](migrations/DRAFT-bills-status-and-fee-catalog.sql) và [runbook](migrations/DRAFT-bills-status-and-fee-catalog-runbook.md) (giữ nguyên không chỉnh sửa; `VARCHAR` + `CHECK (CAST(status AS BINARY) IN (...))` tương thích MySQL 8.4 trên `Bill`, `PendingInitialFeeRequest`, `FeeCampaign`). Xóa/gắn liên kết bill dùng `issueApartmentId` ổn định và giữ khóa căn hộ `ApartmentService.lockApartmentByNumber` của TV2 (R07), chặn đổi `billType` lệch `feeCode`/`campaignId` hoặc biến bill không có `campaignId` thành `CONTRIBUTION` (R09), bỏ placeholder QR và stub SePay giả lập (R08), hoàn thành R12–R15 (bill `CANCELLED` → `NEEDS_REVIEW`, kiểm tra ngày cư trú thực tế chống lập phí sớm, xác thực đợt đóng góp `OPEN` tự nguyện, và kiểm tra `Resident` tồn tại khi nhắc hạn kèm gom hằng số route thông báo chờ đồng bộ TV4/TV5). Nhắc hạn `sendPaymentReminders` lọc khoảng đóng `[today, today+5]` theo `Instant` của `Clock` quy đổi về `Asia/Ho_Chi_Minh`, chỉ gửi `UNPAID` cho đại diện snapshot (R11), vẫn giữ `@EnableScheduling` tắt.

## 7. Kiểm thử và bàn giao

**Kết quả trên nhánh TV3 sau merge `df55c67` (07/12/2026):** `mvn test` trên schema MySQL thử riêng: 29/29 đạt. Hai ca MockMvc mới tạo hóa đơn qua API admin, lọc theo căn/hạn/trạng thái, sửa tiền/hạn, từ chối chuyển hóa đơn sang căn khác, đối chiếu hộ/đại diện trong DB và kiểm tra cả hai đường xóa không để lại ID hóa đơn trong căn. Frontend build thành công; trang gốc local trả HTTP 200. Chưa chạy E2E đăng nhập và CRUD qua trình duyệt. T06 chưa chạy; không coi các ca tích hợp T05 là bằng chứng cho cơ chế tự sinh phí.

- **T05–T06 (TV3 cùng TV2, TV5):** dùng DB thử riêng và dữ liệu giả; chuẩn bị hai căn, hai cư dân, hóa đơn chưa trả/đã trả ở các kỳ khác nhau. Đối với T06, ghi rõ khóa chống trùng và kết quả mong đợi khi thử lại trước khi đánh giá.
- **T07–T08 (TV4 chủ trì):** TV3 đối chiếu trạng thái bill khi giao dịch mô phỏng hợp lệ, lặp hoặc sai tiền; phân biệt xác nhận tay với xác nhận từ nhà cung cấp. So khớp lịch sử và tổng thu theo kỳ, không dùng giao dịch thật.
- **T10 (TV5 chủ trì):** theo dõi cùng nhóm từ lúc admin lập bill, cư dân xem và thanh toán đến khi admin xem thống kê. Ghi bằng chứng từng bước, không coi việc tải được màn hình là đã thanh toán thành công.
- **Ghi kết quả:** các ca trên là kế hoạch, chưa được xác minh bởi bản cập nhật này. Mỗi ca ghi commit, môi trường, dữ liệu giả, thao tác, kỳ vọng, thực tế và trạng thái `NOT RUN`, `PASS`, `FAIL` hoặc `BLOCKED`. Nếu bị chặn, ghi API/quyết định còn thiếu và người phối hợp.
- **PR vào main:** với nhiệm vụ mới dùng nhánh theo quy ước, ví dụ `feat/tv3/bill-cycle`. Chỉ stage file thuộc nhiệm vụ. Trong PR ghi BILL-01/BILL-02, file SHARED và người review, thay đổi API/ERD, lệnh đã chạy và kết quả; ghi quyết định liên module vào nhật ký nhóm hoặc PR.

**Nguồn đối chiếu:** [README](../../../README.md), [hướng dẫn local](../../../LOCAL_SETUP.md), [hướng dẫn nhóm tại commit đã đọc](https://github.com/tuyennt-hust/-BlueMoon/blob/edc458c/AGENTS.md) và [bộ tài liệu trên main tại cùng commit](https://github.com/tuyennt-hust/-BlueMoon/tree/edc458c/docs). Không cần đổi nhánh để tra: ví dụ `git show origin/main:docs/FILE_OWNERSHIP.md` hoặc `git show origin/main:docs/TEST_PLAN.md`.

**Chốt sau review R13–R14 & triển khai `INT-06B.1` (TV5 phê duyệt 10/12):** Pending giữ ngày yêu cầu gốc khi retry, kể cả khi lịch cư trú đổi trong cùng tháng. Import không giữ khóa QL/DV cho hộ chưa tới ngày vào ở. Phát hành đóng góp và đóng đợt dùng khóa trên cùng dòng campaign. Tại `INT-06B.1`, bổ sung `InitialFeeStatus.NEEDS_REVIEW` (`Household.initialFeeStatus` ánh xạ `VARCHAR(20)` và trả qua `HouseholdResponse`), phân biệt `NOT_APPLICABLE` thực sự không áp dụng (`GENUINELY_NOT_APPLICABLE`) với dữ liệu/ngày hiệu lực không hợp lệ (`INVALID_DATA_OR_EFFECTIVE_DATE`), không tự suy diễn dữ liệu legacy thiếu `occupancyType`, nối điểm gọi `ensureInitialFees` trong `HouseholdService` khi tạo hộ có hiệu lực hoặc khi đồng bộ ngày hiệu lực `synchronizeApartmentStatuses` (khóa `Apartment` theo thứ tự ID, không gọi lại khi `addMember` hoặc sửa thông thường), và đồng bộ lại `Household.initialFeeStatus` qua `HouseholdInitialFeeStatusService` ngay sau khi TV3 retry các khoản `WAITING_FOR_PERIOD` (giữ nguyên các khoản `NEEDS_REVIEW` không retry tự động). Scheduler tiếp tục mặc định tắt. Kết quả kiểm tra ghi trong [nhật ký nhóm](../../TASK_LOG.md).

### Giao diện quản trị billing tại `/admin/bill` (10/12)

Trang `/admin/bill` (route cũ, không sửa `routes.js`/`App.js` của TV5) chia thành 3 tab Chakra `Tabs` (`isLazy`, `keepMounted`: tab chỉ gọi API khi mở lần đầu). Mọi lời gọi mới đi qua `FrontEnd/src/views/admin/bill/billingApi.js` (Axios + Bearer từ `localStorage`, không log token, không dùng `services/apiConfig.js`).

| Tab / màn hình | File | API |
|---|---|---|
| Hóa đơn & Lập lô định kỳ — danh sách, tra cứu snapshot, CRUD/hủy/xác nhận tiền mặt (giữ nguyên) | `index.jsx`, `BillTable.js`, `BillModal.js` | `GET/POST /api/admin/bills`, `PUT /api/admin/bills/edit/{id}`… |
| Lập lô định kỳ (T06-07) | `PeriodBatchForm.jsx` | `POST /api/admin/bills/batch` |
| Gợi ý đợt đóng góp khi tạo bill `CONTRIBUTION` | `BillModal.js` | `GET /api/admin/fee-campaigns?status=OPEN` (lọc `mandatory=false`) |
| Danh mục khoản thu — xem/lọc, tạo, sửa, bật/tắt hoạt động (không có xóa) | `FeeTypeManager.jsx` | `GET/POST /api/admin/fee-types`, `GET/PUT /api/admin/fee-types/{id}` |
| Đợt thu — xem/lọc, tạo, chi tiết, đóng, mở lại, tóm tắt `retriedPendingItems` | `FeeCampaignManager.jsx` | `GET/POST /api/admin/fee-campaigns`, `GET /{id}`, `POST /{id}/close`, `POST /{id}/reopen` |
| Phí ban đầu chờ xử lý (chỉ xem, lọc trạng thái) | `FeeCampaignManager.jsx` | `GET /api/admin/fee-campaigns/pending-initial-fees?status=` |

Quyết định khác với bản nháp `TASK_SPEC.md`: lô định kỳ chỉ có `FIXED_COST`/`SERVICE_COST` vì `BillType` và `AdminBillController.issueBatch` chỉ nhận hai loại này (bản nháp liệt kê `MANAGEMENT_FEE`, `PARKING`… không tồn tại trong enum); giữ tên prop `onIssued` và chỉ làm mới bảng khi `created > 0`; danh sách căn bỏ mục trùng trước khi gửi; đóng đợt cần xác nhận, mở lại gọi ngay vì Backend tự chặn bằng `409`.

**Quyết định TV5 đã duyệt (10/12) và việc TV3 đã làm (TV3-FINAL):**
1. **D01 — Link thông báo hóa đơn:**
   - `BillService.BILL_PAYMENT_NOTIFICATION_ROUTE_TEMPLATE` đổi thành `/user/payment?billId=%d`, áp dụng cho thông báo phát hành, nhắc hạn và xác nhận thanh toán.
   - Bỏ `APARTMENT_DETAIL_NOTIFICATION_ROUTE`; thông báo xác nhận thanh toán cũng trỏ về đúng hóa đơn.
   - Thông báo thủ công của admin vẫn có `linkAPI = null`.
   - Quyền sở hữu và trạng thái `PAID`/`CANCELLED` do `PaymentService.createCheckout` kiểm tra.
   - Thông báo cũ trong DB không bị sửa: bấm vào vẫn chỉ đánh dấu đã đọc, như trước.
   - **Còn chờ TV4:** đọc `billId` trên `/user/payment` và hiển thị đúng hóa đơn. Tùy chọn cho TV5: alias link cũ trong `notificationDestination`.
2. **D02 — Vị trí màn hình:** giữ 3 tab trong `/admin/bill`, không tách menu; TV5 tối ưu điều hướng ở giai đoạn UI/UX.
3. **D03 — API contract:** đã bổ sung mục `D03` trong [API contract](../../API_CONTRACT.md) theo implementation thực tế, chờ TV5 review khi nghiệm thu. Mục này ghi một điểm TV5 cần xem: lỗi định dạng `YearMonth`, `LocalDate` hoặc enum bị `GlobalExceptionHandler` chuyển thành `500`.
