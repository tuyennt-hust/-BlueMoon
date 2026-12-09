# BlueMoon — Tổng quan dự án và kế hoạch TV2

**Thành viên:** TV2 (Vũ)
**Nhánh làm việc hiện tại:** `feat/tv2/residence-transition`
**Phạm vi:** Căn hộ, cư dân và ERD
**Trạng thái ERD:** Mô hình nghiệp vụ đã được nhóm duyệt theo xác nhận của TV2 ngày 2026-12-05; schema vật lý, migration và API vẫn cần rà soát theo owner.

## 1. Giới thiệu dự án

BlueMoon là ứng dụng quản lý chung cư dành cho ban quản lý và cư dân. Hệ thống hỗ trợ quản lý căn hộ, hồ sơ cư dân và tài khoản, khoản thu/hóa đơn, thanh toán và thông báo. Mục tiêu tích hợp là để các luồng quản trị và cư dân dùng dữ liệu nhất quán, đồng thời giới hạn dữ liệu theo quyền truy cập.

Tài liệu này tóm tắt phần việc TV2 dựa trên `docs/PROJECT_CONTEXT.md`, `docs/REQUIREMENTS.md`, `docs/TEAM_ASSIGNMENT.md`, `docs/FILE_OWNERSHIP.md` và `docs/ERD.md`.

## 2. Công nghệ sử dụng

| Khu vực | Công nghệ | Vai trò |
|---|---|---|
| Backend | Java 17, Spring Boot 3.4.3, Spring Web, Spring Data JPA, Spring Security, JWT | API, nghiệp vụ, xác thực/phân quyền và truy cập dữ liệu |
| Frontend | React 18, Chakra UI, React Router, Axios | Giao diện admin/cư dân, điều hướng và gọi API |
| Database | MySQL | Lưu tài khoản, căn hộ, cư dân và dữ liệu nghiệp vụ |
| Môi trường local | Docker Compose, Maven Wrapper, npm | Khởi chạy MySQL và phát triển ứng dụng trên máy cá nhân |

Hướng dẫn cấu hình chi tiết nằm trong [`LOCAL_SETUP.md`](../../../LOCAL_SETUP.md). Không đưa mật khẩu, khóa JWT hay dữ liệu cá nhân thật vào tài liệu hoặc Git.

## 3. Các thành phần chính

- **Backend (`Backend/`):** Controller tiếp nhận API, service xử lý nghiệp vụ, repository truy cập DB, entity/DTO biểu diễn dữ liệu, security kiểm soát xác thực và quyền.
- **Frontend (`FrontEnd/`):** các trang quản trị căn hộ/cư dân, trang hồ sơ và các thành phần chi tiết căn hộ; API client kết nối backend.
- **MySQL (`mysql/`):** cấu hình Docker Compose cho database local.
- **Tài liệu (`docs/`):** yêu cầu, bối cảnh, phân công, quyền phụ trách file, API contract, ERD, kế hoạch kiểm thử và nhật ký công việc.

Các luồng có liên quan trực tiếp đến TV2 gồm quản trị căn hộ/cư dân, liên kết tài khoản với hồ sơ cư dân và căn hộ, dữ liệu căn hộ trong màn hình hồ sơ/chi tiết, cùng thông tin căn hộ được dùng khi lập hóa đơn.

## 4. Phần việc của TV2

Theo `docs/TEAM_ASSIGNMENT.md`, TV2 phụ trách:

- Quản lý căn hộ, cư dân, hộ gia đình và thành viên hộ.
- Liên kết `User–Resident–Apartment`.
- Biến động nhân khẩu, tạm trú và tạm vắng.
- Chủ trì ERD và các UI/API thuộc phạm vi căn hộ, cư dân.
- Phối hợp với TV1 về tài khoản/quyền; TV3 về dữ liệu căn hộ dùng để phát sinh phí; TV4 về hóa đơn theo căn hộ; TV5 về ERD và kiểm thử.

### File theo quyền phụ trách

**OWNER** (có thể chủ động sửa trong phạm vi module):

- `Backend/src/main/java/com/example/demo/dto/ApartmentDTO.java`
- `FrontEnd/src/views/admin/apartment/` — `index.jsx`, `ApartmentModal.js`, `ApartmentTable.js`, `ColumnsData.js`, `FilterModal.js`
- `FrontEnd/src/views/admin/dataTables/components/AppartmentIconButton.js`
- `FrontEnd/src/views/admin/dataTables/components/UserListModal.js`
- `FrontEnd/src/views/admin/profile/components/ApartmentDetailModal.js`
- `FrontEnd/src/views/admin/profile/components/UserListModal.js`
- `FrontEnd/src/views/user/profile/components/ApartmentDetailModal.js`
- `FrontEnd/src/views/user/profile/components/UserListModal.js`
- `docs/ERD.md` — TV2 chủ trì nội dung; các quyết định liên module vẫn cần người liên quan duyệt.

**SHARED** (cần thống nhất với người quản lý chính và thành viên bị ảnh hưởng trước khi sửa):

- Backend: `ApartmentConfig`, `AdminListApartmentController`, `ApartmentAPIController`, `ResidentController`, `UserApartmentDetailController`, `ResidentDTO`, entity `Apartment`/`Resident`, repository `ApartmentRepository`/`ResidentRepository`, `ResidentService`, `ApartmentService`, các enum căn hộ/cư trú và validator căn hộ.
- Frontend: `FrontEnd/src/views/admin/user/` và hai `ApartmentList.js` trong hồ sơ admin/cư dân.
- Các DTO/entity/controller tài khoản của TV1, dữ liệu hóa đơn của TV3/TV4 và file tích hợp của TV5 chỉ được đọc theo vai trò `DEPENDENCY` hoặc sửa sau khi thống nhất.

Kiểm tra bảng đầy đủ trong [`docs/FILE_OWNERSHIP.md`](../../FILE_OWNERSHIP.md) trước mỗi thay đổi. File `LEGACY` hoặc `UNASSIGNED` cần kiểm tra consumer và xác định người phụ trách trước khi sửa.

## 5. Kế hoạch thực hiện

| Ưu tiên | Việc nhỏ | Kết quả cần đạt | Phối hợp / điều kiện |
|---:|---|---|---|
| 1 | Rà luồng căn hộ và cư dân đang có | Đã lập đối chiếu tĩnh luồng hiện tại với mô hình đích | Hoàn thành phân tích; chưa kiểm tra runtime |
| 2 | Chốt mô hình nghiệp vụ ERD | Mô hình hộ, cư dân, lịch sử cư trú và nguyên tắc hóa đơn đã được nhóm duyệt | Ghi tại `docs/ERD.md`; API và schema vật lý còn theo owner |
| 3 | Lập kế hoạch thay đổi theo file và phụ thuộc | Xác định file OWNER/SHARED, consumer và thứ tự triển khai | Đã rà quyền và luồng liên quan; chưa động vào file SHARED |
| 4 | Phối hợp API và lưu hóa đơn theo hộ/thời kỳ | Giữ hành vi hóa đơn, thanh toán và quyền truy cập tương thích | PR #3 đã merge; luồng nhắc hạn và thanh toán thực tế còn cần TV3/TV4 rà soát |
| 5 | Chọn cách chuyển dữ liệu hiện có | Chỉ chuyển cặp liên kết cũ khớp ở hai phía; admin xác nhận đại diện; dùng ngày chuyển đổi làm mốc theo dõi, không coi là ngày chuyển đến thật; giữ liên kết cũ trong giai đoạn tương thích | Nguyên tắc được nhóm đồng ý ngày 2026-12-07; chưa chạy trên DB |
| 6 | Sửa lỗi review PR #3 | Lịch sử đại diện, khóa chống hộ chồng lấn/yêu cầu trùng, nối lịch chuyển căn rõ ràng, xóa tài khoản an toàn với hồ sơ lịch sử | Đã merge vào `main`; nhật ký nhóm ghi suite 27/27 tại commit hoàn thiện PR. Đây là kết quả của nhóm, không phải test mới chạy tại local trong lượt này |
| 7 | Kiểm tra luồng căn hộ/cư dân bằng dữ liệu giả | Ghi kết quả thêm/sửa/lọc căn hộ, liên kết hộ và lịch sử chuyển căn | Chưa chạy runtime trong lượt hiện tại. Lệnh tìm Docker/MySQL không thấy công cụ; cần DB thử riêng. Lệnh `mvn -DskipTests compile` sau đồng bộ `main` trả `BUILD SUCCESS`, nhưng Maven báo các class đã up-to-date nên không biên dịch lại source; runtime/test chưa chạy |
| 8 | Lập thứ tự chuyển các luồng đọc/ghi sang Household | Chuyển thay đổi nơi cư trú sang API hộ; giữ liên kết cũ tới khi từng consumer được chuyển | Nguyên tắc chuyển đổi đã thống nhất ngày 2026-12-07; triển khai ở controller/service `SHARED` cần TV1, TV3 và TV5 rà từng consumer trước |
| 9 | Đồng bộ trạng thái căn và nối hộ mới với phát sinh phí | Scheduler TV2 đồng bộ `ApartmentStatus` hằng ngày theo hộ có hiệu lực; khi TV3 bàn giao service, xử lý hộ `PENDING` và gọi idempotent | `SchedulingConfig` và tác vụ đồng bộ trạng thái đã có, mặc định tắt; chưa bật vì `BillService.sendPaymentReminders` có nguy cơ nhắc người mới về hóa đơn cũ. TV3 chưa bàn giao `InitialFeeService`/T06, chưa chốt kỳ chưa mở và cách biểu diễn pending/lỗi. Chờ TV3/TV5 xác nhận trước tích hợp |
| 10 | Báo cáo đối soát trước migration | Báo cặp liên kết cũ khớp/lệch theo hai phía; admin xác nhận đại diện trước khi dùng API hiện có tạo hộ/thành viên | TV5 phụ trách báo cáo chỉ đọc; TV2 chưa chạy trên database vì chưa có DB thử local |
| 11 | Xem lịch sử hộ trên giao diện admin | Giao diện đọc lịch sử hộ/thành viên | Tạm dừng theo yêu cầu TV2 tập trung backend; không có thay đổi frontend nào được giữ lại |
| 12 | Sửa validation backend cho dữ liệu căn hộ | Constraints đúng kiểu dữ liệu và kiểm tra số căn hộ không gọi nhầm validator tên tài khoản | Đã sửa constraints, thêm validator riêng và bật `@Valid` cho endpoint tạo/sửa căn hộ; dùng ID căn hộ ổn định và kiểm tra trùng số căn. Commit `a9a7fb7`; compile bằng JDK 17/Maven 3.9.9 thành công ngày 2026-12-07, chưa chạy test tích hợp. |

## 6. Các việc phối hợp kỹ thuật còn lại

Mô hình nghiệp vụ đã được duyệt; các điểm dưới đây là bước phối hợp kỹ thuật trước khi triển khai, không phải yêu cầu duyệt lại mô hình:

1. TV3/TV4/TV5 rà việc nhắc hạn hóa đơn: hiện `BillService.sendPaymentReminders` lấy cư dân hiện tại qua căn hộ, có thể nhắc người mới về hóa đơn cũ. Chưa thay đổi vì liên quan quyền, người nhận và dữ liệu hóa đơn của các module khác.
2. TV5 cùng TV2 xác định cách chạy đối soát chỉ đọc, báo cặp liên kết lệch và rà FK/index/validation; dùng ngày chuyển đổi làm mốc theo dõi, không backfill ngày chuyển đến hay hóa đơn cũ thiếu căn cứ.
3. TV3 đã xác nhận `RENT` là hộ thuê; phí dịch vụ/quản lý áp dụng cho cả chủ ở và hộ thuê, phí thuê chỉ áp dụng cho `RENTAL`. Tạm vắng không tự kết thúc cư trú. Quy tắc phí khi đổi hộ giữa kỳ vẫn chờ TV3 xác nhận.
4. TV1/TV2/TV5 chuyển màn hình/API cập nhật cư dân khỏi việc sửa trực tiếp `apartmentNumbers`; nơi cư trú mới phải qua luồng hộ/thành viên có ngày hiệu lực.
5. TV3 cung cấp `InitialFeeService.ensureInitialFees(householdId, effectiveFrom)` cùng T06. Khóa TV3 xác nhận cho phí tính theo căn/kỳ là `apartmentId + period + feeCode`; TV2 chỉ tích hợp sau khi service sẵn sàng và trạng thái chờ/lỗi đã được xác định.
6. Thống nhất thứ tự chuyển từng consumer và thời điểm ngừng ghi liên kết cũ; không xóa liên kết cũ trước khi hoàn tất chuyển đổi.

PR #3 đã xử lý các lỗi review về lịch sử cư trú, đổi đại diện và tài khoản có hóa đơn; các mục này không còn là đầu việc sửa PR #3. Các nguyên tắc chuyển đổi ở mục 5 được nhóm đồng ý ngày 2026-12-07, nhưng chi tiết migration và interface phí vẫn cần owner rà soát.

### Quan sát tích hợp từ mã (đọc tĩnh, chưa chạy)

- `ApartmentService.updateResident` tạo một số hóa đơn khi căn hộ từ chưa có cư dân sang có cư dân. Các route hộ mới hiện không gọi phương thức này.
- `AdminListUserController` có đường cập nhật cư dân gọi đồng bộ căn hộ trước, rồi tiếp tục gọi `UserService.updateUser`; hai luồng cùng sửa liên kết cư dân/căn hộ và có thể lặp tác dụng phụ tạo phí.
- Luồng xóa tài khoản đã được sửa trong PR #3 theo review; cần giữ kết quả đó khi chuyển consumer sang Household.
- `BillService.sendPaymentReminders` tra cư dân đang liên kết với căn hộ hiện tại và gửi nhắc hạn cho họ. Theo quyết định về hóa đơn lịch sử, đây có thể gửi thông tin hóa đơn cũ cho cư dân đến sau; cần TV1, TV3 và TV4 rà quyền/người nhận.

Các điểm trên là khoảng cách giữa luồng legacy và mô hình mới, không phải bằng chứng runtime. Các luồng hóa đơn/phí tiếp tục thuộc owner tương ứng.

## 7. Kiểm tra môi trường hiện tại

Lần kiểm tra ngày 2026-12-07 thấy JDK 17 tại `C:\Program Files\Eclipse Adoptium\jdk-17.0.18.8-hotspot\`, Maven Wrapper 3.9.9 và Node/npm có sẵn. Java mặc định của terminal vẫn là 25.0.2 nên cần đặt `JAVA_HOME` trỏ tới JDK 17 khi chạy backend; PowerShell cần gọi `npm.cmd`. Docker và MySQL service chưa được tìm thấy. Nhánh làm việc hiện tại là `feat/tv2/residence-transition`.

Đây là kiểm tra sự hiện diện/phiên bản công cụ, chưa phải kết quả chạy ứng dụng. Xem các bước khởi động và cấu hình trong [`LOCAL_SETUP.md`](../../../LOCAL_SETUP.md); dùng dữ liệu thử riêng và không dùng database chứa dữ liệu cần giữ.

## 8. Tài liệu tham chiếu

- [Bối cảnh dự án](../../PROJECT_CONTEXT.md)
- [Yêu cầu hệ thống](../../REQUIREMENTS.md)
- [Phân công thành viên](../../TEAM_ASSIGNMENT.md)
- [Quyền phụ trách file](../../FILE_OWNERSHIP.md)
- [ERD — mô hình nghiệp vụ nhóm đã duyệt](../../ERD.md)
- [API contract](../../API_CONTRACT.md)
- [Kế hoạch kiểm thử](../../TEST_PLAN.md)
- [Nhật ký công việc](../../TASK_LOG.md)
- [Hướng dẫn chạy local](../../../LOCAL_SETUP.md)

## 9. Bổ sung theo xác nhận TV5 (2026-12-08)

- Đã thêm `InitialFeeStatus` và `Household.initialFeeStatus` nullable; hộ mới bắt đầu ở `PENDING`, dữ liệu legacy để `NULL`. Chỉ đổi sang `COMPLETED` sau khi TV3 tạo hoặc xác minh đủ phí.
- Đã thêm `SchedulingConfig` bật/tắt bằng `bluemoon.scheduling.enabled` (mặc định `false`), timezone `Asia/Ho_Chi_Minh`, và lịch hằng ngày đồng bộ `ApartmentStatus` theo hộ có hiệu lực.
- Không suy diễn `occupancyType = NULL`; scheduler giữ nguyên trạng thái căn hộ để chờ đối soát. Chưa bật lịch toàn hệ thống hay tích hợp phí trước khi TV3 sửa nhắc hóa đơn lịch sử và bàn giao `InitialFeeService` cùng quy tắc hoàn tất.
- R01–R03 và R05 theo review commit `13fc8af` đã triển khai; TV1 đồng ý R02, TV3 đồng ý R03. Đổi số căn có liên kết cư dân/hóa đơn trả 409; sửa thuộc tính khác khi giữ số căn vẫn cho phép. Không sửa snapshot hóa đơn.
- R04 chưa tích hợp `InitialFeeService` của TV3. Trên `origin/feature/tv3-billing` hiện có interface/result/implementation tại `6d54ecd` và commit bàn giao `d79176d`; chờ TV5 review và điều phối INT-06B. Scheduler tiếp tục mặc định tắt.
- TV4 xác nhận thanh toán/lịch sử theo `Bill.id` và snapshot đại diện, không theo người đang ở căn. Mã nguồn hiện có `Bill.householdId` cùng snapshot đại diện, nhưng việc migration/API expose chưa xác nhận; cần TV4 làm rõ chênh lệch branch. TV3 cần xác nhận cách gắn hóa đơn lập bù vào hộ/kỳ cũ, không suy ra từ `createdAt` nếu ngày hiệu lực khác.
- TV3 đã thống nhất quy tắc kỳ phí, khóa chống trùng, xử lý kỳ chưa mở và tiêu chí T06. Interface/result/implementation hiện có trên `origin/feature/tv3-billing` tại `6d54ecd` (commit bàn giao `d79176d`), nhưng TV5 chưa review/điều phối INT-06B. Trước khi nối scheduler cần TV3/TV5 thống nhất cách ánh xạ kết quả từng khoản, nhất là `NEEDS_REVIEW`, vào `InitialFeeStatus`. T06 là tiêu chí nghiệm thu đã thống nhất; chưa có kết quả test được xác nhận nên không ghi PASS.
- Không chạy migration; không chạy kiểm thử MySQL do `TEST_DB_URL` chưa cấu hình và cổng 3306/3307 không hoạt động. Unit test mục tiêu: 25/25 PASS (`HouseholdServiceTest`, `HouseholdEffectiveDateSchedulerTest`, `SchedulingConfigTest`, `ProjectTimeConfigurationTest`, `ApartmentServiceTest`, `AdminListApartmentControllerTest`); `git diff --check` sẽ được kiểm tra trước commit.

- TV5 xác nhận migration assessment 14/16 PASS, 2 REVIEW và regression MySQL 41/41 là kết quả từ môi trường TV5; chưa có migration nào chạy. Gửi commit `f685c57` cho TV5 chạy kiểm thử nhánh TV2 riêng; INT-06A vẫn DRAFT.
- Ngày 2026-12-09, chạy lại bộ test mục tiêu TV2 trên commit `f685c57`: Maven `BUILD SUCCESS`, 25/25 pass (HouseholdService, scheduler, SchedulingConfig, project Clock, ApartmentService và controller căn hộ). Đây là unit/controller test local; kiểm thử MySQL chưa chạy vì `TEST_DB_URL` chưa cấu hình và cổng MySQL local không sẵn sàng.
- Review bổ sung 09/12: TV1/TV3 đồng ý khóa `Apartment` theo ID chung. Đã áp dụng khóa và refresh entity trước khi kiểm tra lại số căn trong luồng đổi số căn, thêm/xóa cư dân, tạo Bill; các luồng thay đổi nhiều căn khóa theo ID tăng dần. Đã sửa `deleteResident(Resident)` sao chép tập số căn trước khi xóa và bỏ cập nhật `ApartmentStatus` thủ công trong endpoint đồng bộ cư dân legacy.
- Thêm test đúng overload xóa cư dân, test BillService khóa căn trước khi tạo Bill, test hủy lịch tại 00:05 giờ Việt Nam với JVM UTC, và hai test concurrency dùng MySQL cho resident/Bill so với đổi số căn. Bộ unit/controller hiện đạt 32/32 PASS; test MySQL concurrency đã biên dịch nhưng chưa chạy do thiếu biến kết nối và MySQL local không hoạt động. Sau khi push, gửi reviewer SHA mới và nêu rõ giới hạn kiểm thử MySQL.
