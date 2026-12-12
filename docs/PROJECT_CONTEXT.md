# Bối cảnh dự án BlueMoon

Cập nhật ngày 2026-12-02 từ báo cáo NHIỆM VỤ 01 và bối cảnh local lập ngày 2026-11-30. BlueMoon phục vụ ban quản lý và cư dân trong việc quản lý căn hộ, thu phí và đóng góp. Tên BlueMoon được dùng thống nhất trong bộ tài liệu. Các nhận định về triển khai hiện tại dựa trên kiểm tra tĩnh. Trạng thái kiểm thử xem [kế hoạch kiểm thử](TEST_PLAN.md).

## Thành viên

Nhóm BlueMoon gồm TV1 (Vinh), TV2 (Vũ), TV3 (Thành), TV4 (Phúc), TV5 (Tuyền). Xem [phân công](TEAM_ASSIGNMENT.md) để biết phạm vi của từng thành viên.

## Kiến trúc hiện tại

| Khu vực | Đường dẫn | Vai trò |
|---|---|---|
| Backend | `Backend/src/main/java/com/example/demo/` | Java 17, Spring Boot 3.4.3, Spring Web, JPA, Spring Security, JWT. Controller gọi service. Service dùng repository, DTO và entity |
| Cấu hình backend | `Backend/pom.xml`, `Backend/src/main/resources/application.properties`, `Backend/Dockerfile` | Maven, cấu hình MySQL/JPA, session, SMTP, JWT, đóng gói backend. Backend cấu hình cổng 9090 |
| Frontend | `FrontEnd/src/` | React 18, Chakra UI, React Router, Axios. `index.js` → `App.js` → layout và `routes.js`. Các view theo auth/admin/user. `SidebarContext` chia sẻ trạng thái sidebar |
| Database local | `mysql/docker-compose.yml` | MySQL qua Docker Compose. Hibernate hiện dùng `ddl-auto=update`. Báo cáo chưa tìm thấy migration SQL |
| Hướng dẫn và dữ liệu | [README](../README.md), [chạy local](../LOCAL_SETUP.md) | Hướng dẫn setup. Dùng cấu hình môi trường trên từng máy, dữ liệu thử riêng và lockfile frontend đã có |

Giữ frontend/backend tách biệt theo kiến trúc hiện tại. Các README và CHANGELOG dưới `FrontEnd/` có nguồn gốc Horizon UI. Bản README gốc đã có liên kết tới hướng dẫn local. Đối chiếu hướng dẫn với cấu hình đang dùng khi xác minh triển khai.

## Các luồng có mã

- **Xác thực.** Đăng nhập, đăng ký tạm qua session, OTP email, đặt lại và đổi mật khẩu. React lưu Bearer JWT. FINAL-02B tắt bootstrap admin mặc định và dùng secret theo môi trường khi tạo quản trị viên đầu tiên. TV5 đã duyệt `RESIDENT → ROLE_USER` và quy ước 401/403 tại TV1-FINAL-02. Cần kiểm tra validation, cấu hình SMTP và cookie, ma trận quyền theo dữ liệu và liên kết `User`–`Resident`. [API contract](API_CONTRACT.md#chuẩn-hóa-authority-và-quyền-truy-cập--tv5-phê-duyệt-tại-tv1-final-02)
- **Căn hộ và cư dân.** Admin có danh sách, bộ lọc, thêm/sửa/xóa căn hộ và thao tác với tài khoản–cư dân. Cư dân xem hồ sơ và chi tiết căn hộ. `User.residentId`, `Resident.apartmentNumbers` và `Apartment.residentIds` là các liên kết bằng giá trị định danh. Hai overload tạo tài khoản cập nhật liên kết căn hộ khác nhau.
- **Hóa đơn.** Có CRUD, tìm/lọc, quản lý trạng thái đơn giản và sinh một số phí khi căn hộ có cư dân đầu tiên. `Bill.apartmentNumber` và `Apartment.billIds` được lưu ở hai phía. Có mã đơn giá, QR, tham chiếu thanh toán và phần nhắc hạn. Hai view tạo hóa đơn tiện ích theo lô và điện nước chưa gắn route, một số lời gọi của chúng chưa có mapping backend.
- **Thanh toán và thông báo.** Có xác nhận thanh toán thủ công, dữ liệu QR trên hóa đơn và trang cư dân đọc hóa đơn theo căn hộ. Modal thanh toán còn giữ chỗ. Chưa thấy webhook SePay hoạt động trong luồng mã, mô hình giao dịch riêng, lịch sử và thống kê thu phí thực. Có dịch vụ lưu thông báo và API gửi tay. Nhóm API cho navbar đọc/xóa thông báo còn thiếu.
- **Tài nguyên cũ.** Có HTML Mazer, dashboard Horizon UI dùng dữ liệu mẫu và các nhánh bảng/hồ sơ cũ. Hai component trong `admin/dataTables/components/` vẫn được màn hình căn hộ sử dụng. Xem [kiểm kê file](FILE_OWNERSHIP.md) trước khi thay đổi.

Ứng viên FINAL-02A-FIX bổ sung đường đọc hóa đơn chưa trả theo snapshot đại diện. Sau khi chuyển căn, cư dân vẫn thấy hóa đơn được giao lúc phát hành. Quyền đọc dữ liệu căn hộ và hộ gia đình tiếp tục theo membership hiện hành. [API contract](API_CONTRACT.md#final-02a--quyền-đọc-dữ-liệu-và-căn-hộ-legacy-draft-tv1tv2tv3tv4tv5)

## Ưu tiên tích hợp

1. Chốt liên kết dữ liệu căn hộ/cư dân, quyền truy cập theo dữ liệu và các mục API contract còn DRAFT.
2. Chốt loại khoản thu, kỳ thu và quy tắc chống trùng trước khi nối hai view tiện ích.
3. Xác minh luồng thanh toán đầu cuối, thống nhất webhook, đối soát, thông báo và thống kê.
4. Rà cấu hình email, local setup và khả năng triển khai. Bổ sung dữ liệu demo giả, kiểm thử luồng chính và tài liệu sử dụng.

Bối cảnh và tiến độ dùng chung được cập nhật tại đây và [TASK_LOG.md](TASK_LOG.md). Bản cùng tên ở gốc là bản ghi local trước khi có bộ tài liệu nhóm.
