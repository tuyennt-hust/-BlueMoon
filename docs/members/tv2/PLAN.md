# BlueMoon — Tổng quan dự án và kế hoạch TV2

**Thành viên:** TV2 (Vũ)
**Nhánh làm việc hiện tại:** `feat/tv2/resident-history`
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
| 4 | Phối hợp API và lưu hóa đơn theo hộ/thời kỳ | Giữ hành vi hóa đơn, thanh toán và quyền truy cập tương thích | TV2–TV3–TV4, phối hợp TV1/TV5; chưa sửa module người khác |
| 5 | Chọn cách chuyển dữ liệu hiện có | Bảo toàn liên kết căn hộ/cư dân/hóa đơn trước khi thay cấu trúc | Lập cùng TV5 và owner database; chưa chạy migration |
| 6 | Sửa lỗi review PR #3 | Lịch sử đại diện, khóa chống hộ chồng lấn/yêu cầu trùng, nối lịch chuyển căn rõ ràng, xóa tài khoản an toàn với hồ sơ lịch sử | Đã cập nhật trên `feat/tv2/resident-history`; 8 unit test mới qua; cần kiểm thử MySQL |
| 7 | Kiểm tra luồng căn hộ/cư dân bằng dữ liệu giả | Ghi kết quả thêm/sửa/lọc căn hộ, liên kết hộ và lịch sử chuyển căn | `clean test` biên dịch thành công; 8 unit test qua; test toàn bộ dừng tại `DemoApplicationTests` do MySQL local từ chối kết nối |

## 6. Các vấn đề cần thống nhất trước khi triển khai

Mô hình nghiệp vụ đã được duyệt; các điểm dưới đây là bước phối hợp kỹ thuật trước khi triển khai, không phải yêu cầu duyệt lại mô hình:

1. TV1 rà thay đổi đã duyệt cho thao tác xóa tài khoản: transaction dùng chung, xóa User nhưng giữ Resident khi HouseholdMember tham chiếu; thống nhất chính sách khóa tài khoản và quyền xem hóa đơn lịch sử.
2. TV3/TV4/TV5 xác định cách hóa đơn và nhắc hạn dựa trên hộ/đại diện theo thời kỳ; hiện nhắc hạn dùng danh sách cư dân hiện tại của căn hộ.
3. TV5 cùng TV2 rà khóa ngoại, index, validation và phương án chuyển dữ liệu hiện tại.
4. TV3 xác nhận nhánh phí `RENT` và ảnh hưởng phí khi tạm vắng trước khi thay đổi logic phát sinh phí.
5. TV1/TV3 rà luồng cập nhật cư dân: `AdminListUserController` gọi cập nhật căn hộ, sau đó `UserService.updateUser` cũng gỡ/thêm liên kết và có thể chạy lại logic tạo hóa đơn đầu vào căn hộ. Chưa thay đổi vì đây là vùng `SHARED` và ảnh hưởng phí.
6. TV3 xác nhận luồng tạo hộ/thành viên mới có gọi cơ chế sinh phí hiện tại trong `ApartmentService` hay tách riêng việc sinh phí theo kỳ. Hiện API hộ mới không gọi cơ chế này.
7. Các thành viên thống nhất thứ tự PR và cách tích hợp nếu có thay đổi vào file `SHARED`.

### Quan sát tích hợp từ mã (đọc tĩnh, chưa chạy)

- `ApartmentService.updateResident` tạo một số hóa đơn khi căn hộ từ chưa có cư dân sang có cư dân. Các route hộ mới hiện không gọi phương thức này.
- `AdminListUserController` có đường cập nhật cư dân gọi đồng bộ căn hộ trước, rồi tiếp tục gọi `UserService.updateUser`; hai luồng cùng sửa liên kết cư dân/căn hộ và có thể lặp tác dụng phụ tạo phí.
- `AdminListUserController` có thao tác khóa/xóa tài khoản gỡ cư dân khỏi căn hộ; luồng xóa còn gọi xóa hồ sơ cư dân. Điều này cần đổi sang kết thúc cư trú có lịch sử, sau khi TV1 và TV2 thống nhất vòng đời tài khoản.
- `BillService.sendPaymentReminders` tra cư dân đang liên kết với căn hộ hiện tại và gửi nhắc hạn cho họ. Theo quyết định về hóa đơn lịch sử, đây có thể gửi thông tin hóa đơn cũ cho cư dân đến sau; cần TV1, TV3 và TV4 rà quyền/người nhận.

Các điểm trên là khoảng cách giữa luồng legacy và mô hình mới, không phải bằng chứng runtime. Luồng xóa tài khoản đã được Vinh duyệt để sửa; các điểm hóa đơn/phí tiếp tục chờ owner tương ứng.

## 7. Kiểm tra môi trường hiện tại

Lần kiểm tra môi trường trước cho thấy máy có JDK 17 tại `C:\Program Files\Eclipse Adoptium\jdk-17.0.18.8-hotspot\`, nhưng Java mặc định của terminal là 25.0.2; cần đặt `JAVA_HOME` trỏ tới JDK 17 trước khi chạy backend. Có Node 26.13.1 và npm 11.20.0; PowerShell cần gọi `npm.cmd` do chính sách chặn `npm.ps1`. Docker chưa được tìm thấy trong PATH. Chưa có các file cấu hình local `mysql/.env`, `Backend/.env.local`, `FrontEnd/.env`. Nhánh hiện tại được xác nhận là `feat/tv2/resident-history`.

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
