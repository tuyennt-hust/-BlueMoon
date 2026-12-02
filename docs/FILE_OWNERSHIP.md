# Quyền phụ trách file BlueMoon

Kiểm kê gốc từ NHIỆM VỤ 01, ngày 2026-12-02. Mỗi hàng chi tiết ứng với một đường dẫn tương đối từ gốc repository. Thư viện và tài nguyên Mazer được kiểm kê theo cây ở cuối bảng. Phân công nghiệp vụ xem [TEAM_ASSIGNMENT.md](TEAM_ASSIGNMENT.md).

Mã thành viên trong bảng tương ứng với TV1 (Vinh), TV2 (Vũ), TV3 (Thành), TV4 (Phúc), TV5 (Tuyền).

## Quyền chỉnh sửa

| Phân loại | Quyền đề xuất |
|---|---|
| OWNER | Một thành viên chịu trách nhiệm chính, được chủ động sửa trong phạm vi module. Vẫn phối hợp khi đổi giao diện dữ liệu hoặc ảnh hưởng module khác |
| SHARED | Một người quản lý chính. Thống nhất với người đó và thành viên bị ảnh hưởng trước khi chỉnh sửa |
| DEPENDENCY | Đọc để hiểu phụ thuộc. Việc tham chiếu không cấp quyền sửa |
| LEGACY | Mã mẫu, bản cũ hoặc ứng viên không còn sử dụng. Kiểm tra route, import hoặc consumer và thống nhất với người liên quan trước khi sửa hay loại bỏ |
| UNASSIGNED | Chưa có người chịu trách nhiệm chính. Xác định phạm vi và người phụ trách trước khi thay đổi |

**Mức phụ thuộc.** Cao là file có nhiều consumer, giao điểm dữ liệu hoặc cấu hình toàn hệ thống. Vừa là file phụ thuộc các thành phần của một luồng hoặc một số module. Thấp là file có ít quan hệ đã thấy hoặc thuộc tài nguyên cũ. **Có nối** nghĩa là đã thấy mapping, lời gọi hoặc import theo kiểm tra tĩnh.

## Backend Java

| STT | Đường dẫn file | Chức năng | Module | TV chính | Phối hợp | Phân loại | Trạng thái | Phụ thuộc |
|---:|---|---|---|---|---|---|---|---|
| 1 | `Backend/src/main/java/com/example/demo/DemoApplication.java` | Điểm vào Spring Boot và quét package | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | cao |
| 2 | `Backend/src/main/java/com/example/demo/config/AdminUserInitializer.java` | Khởi tạo sẵn Resident và tài khoản quản trị | Tài khoản và phân quyền | TV1 | TV2, TV5 | SHARED | Có mã seed | cao |
| 3 | `Backend/src/main/java/com/example/demo/config/ApartmentConfig.java` | Seed căn hộ khi bảng trống | Căn hộ và cư dân | TV2 | TV5 | SHARED | Vòng lặp tạo 50 căn | vừa |
| 4 | `Backend/src/main/java/com/example/demo/controller/AuthController.java` | Xác thực qua AuthenticationManager, trả JWT từ JwtService | Tài khoản và phân quyền | TV1 | — | OWNER | Có lời gọi UI | cao |
| 5 | `Backend/src/main/java/com/example/demo/controller/RegisterController.java` | Validate UserDTO, lưu thông tin đăng ký vào session | Tài khoản và phân quyền | TV1 | — | OWNER | Có lời gọi UI | cao |
| 6 | `Backend/src/main/java/com/example/demo/controller/RegisterAuthController.java` | Gửi, gửi lại và xác minh OTP. Gọi UserService tạo tài khoản | Tài khoản và phân quyền | TV1 | — | OWNER | Có lời gọi UI | cao |
| 7 | `Backend/src/main/java/com/example/demo/controller/ForgotPasswordController.java` | Tiếp nhận yêu cầu OTP đặt lại và chuyển cho OTPService | Tài khoản và phân quyền | TV1 | — | OWNER | Có lời gọi UI | vừa |
| 8 | `Backend/src/main/java/com/example/demo/controller/AdminController.java` | API cũ cho trang chủ admin và đổi mật khẩu qua UserService | Tài khoản và phân quyền | TV1 | — | OWNER | Mapping còn đăng ký, consumer ở nhánh cũ | vừa |
| 9 | `Backend/src/main/java/com/example/demo/controller/AdminListUserController.java` | CRUD/kích hoạt tài khoản qua UserService, ResidentService, ApartmentService | Tài khoản và phân quyền | TV1 | TV2 | SHARED | Có lời gọi UI | cao |
| 10 | `Backend/src/main/java/com/example/demo/controller/UserController.java` | Hồ sơ theo Principal, tra User và Resident, đổi mật khẩu | Tài khoản và phân quyền | TV1 | TV2, TV4 | SHARED | Hồ sơ và thanh toán cùng đọc | cao |
| 11 | `Backend/src/main/java/com/example/demo/controller/AdminListApartmentController.java` | Thêm, sửa, xóa, xem căn hộ và cư dân qua ApartmentService, ResidentService | Căn hộ và cư dân | TV2 | TV1, TV3 | SHARED | Có lời gọi UI | cao |
| 12 | `Backend/src/main/java/com/example/demo/controller/ApartmentAPIController.java` | Danh sách, lọc, tầng, đổi trạng thái căn hộ theo lô | Căn hộ và cư dân | TV2 | TV1, TV3 | SHARED | UI căn hộ và tiện ích tham chiếu | cao |
| 13 | `Backend/src/main/java/com/example/demo/controller/ResidentController.java` | Lọc cư dân, ghép tài khoản, đồng bộ cư dân ở căn hộ | Căn hộ và cư dân | TV2 | TV1 | SHARED | UI dùng nhánh lọc admin | cao |
| 14 | `Backend/src/main/java/com/example/demo/controller/UserApartmentDetailController.java` | Ghép căn hộ, cư dân, hóa đơn từ ba service | Căn hộ và cư dân | TV2 | TV1, TV3, TV4 | SHARED | Hồ sơ và thanh toán cùng gọi | cao |
| 15 | `Backend/src/main/java/com/example/demo/controller/AdminBillController.java` | CRUD hóa đơn và xác nhận thanh toán thủ công qua BillService | Khoản thu và hóa đơn | TV3 | TV1, TV4 | SHARED | CRUD và xác nhận tay có lời gọi UI | cao |
| 16 | `Backend/src/main/java/com/example/demo/controller/BillAPIController.java` | Danh sách, lọc, chi tiết, đánh dấu đã trả và xóa qua BillService | Khoản thu và hóa đơn | TV3 | TV1, TV4 | SHARED | UI hiện tại gọi bộ lọc | cao |
| 17 | `Backend/src/main/java/com/example/demo/controller/AdminNotificationController.java` | Gửi/ghi nhận thông báo thủ công, chuẩn bị và gửi theo lô | Thông báo dùng chung | TV5 | TV1, TV2 | SHARED | Gửi trực tiếp có consumer. Gửi theo lô lệch contract | cao |
| 18 | `Backend/src/main/java/com/example/demo/dto/UserDTO.java` | Dữ liệu tự đăng ký, kèm hồ sơ và số căn hộ | Tài khoản và phân quyền | TV1 | TV2 | SHARED | Controller sử dụng | cao |
| 19 | `Backend/src/main/java/com/example/demo/dto/ManualUserDTO.java` | Dữ liệu admin thêm tài khoản thủ công, kèm role và hồ sơ cư dân | Tài khoản và phân quyền | TV1 | TV2 | SHARED | Controller sử dụng | cao |
| 20 | `Backend/src/main/java/com/example/demo/dto/ProfileEditDTO.java` | Khung sửa hồ sơ rỗng | Tài khoản và phân quyền | — | TV1 | LEGACY | Chưa thấy consumer | thấp |
| 21 | `Backend/src/main/java/com/example/demo/dto/UserCreationRequest.java` | Request tạo tài khoản trước đây | Tài khoản và phân quyền | — | TV1 | LEGACY | Chưa thấy consumer | thấp |
| 22 | `Backend/src/main/java/com/example/demo/dto/ApartmentDTO.java` | Dữ liệu tạo/sửa căn hộ và khai báo validation | Căn hộ và cư dân | TV2 | — | OWNER | Controller dùng. Rà kích hoạt validation | vừa |
| 23 | `Backend/src/main/java/com/example/demo/dto/ResidentDTO.java` | Dữ liệu sửa cư dân, căn hộ, trạng thái và vai trò tài khoản | Căn hộ và cư dân | TV2 | TV1 | SHARED | Nhánh quản trị sử dụng | cao |
| 24 | `Backend/src/main/java/com/example/demo/dto/BillDTO.java` | Dữ liệu tạo/sửa bill, kiểm tra căn hộ, tiền và hạn | Khoản thu và hóa đơn | TV3 | TV2 | SHARED | AdminBillController dùng | cao |
| 25 | `Backend/src/main/java/com/example/demo/dto/BillEditDTO.java` | DTO sửa hóa đơn dự kiến | Khoản thu và thanh toán | — | TV3 | LEGACY | API sửa hiện nhận BillDTO | thấp |
| 26 | `Backend/src/main/java/com/example/demo/dto/ResidentContributionDTO.java` | Khung dữ liệu đóng góp, QR, trạng thái trả và hóa đơn | Khoản thu và thanh toán | — | TV3, TV4 | LEGACY | Chưa thấy luồng gọi | vừa |
| 27 | `Backend/src/main/java/com/example/demo/dto/NotificationRequestDTO.java` | Danh sách ID cư dân và nội dung thông báo | Thông báo dùng chung | TV5 | TV1, TV2 | SHARED | API thông báo dùng | vừa |
| 28 | `Backend/src/main/java/com/example/demo/entity/User.java` | Tài khoản, role chuỗi, kích hoạt và residentId | Tài khoản và phân quyền | TV1 | TV2 | SHARED | JPA, đăng nhập, quản trị | cao |
| 29 | `Backend/src/main/java/com/example/demo/entity/Apartment.java` | Căn hộ, loại, trạng thái, tập ID cư dân và hóa đơn | Căn hộ và cư dân | TV2 | TV1, TV3, TV4 | SHARED | JPA và nhiều API | cao |
| 30 | `Backend/src/main/java/com/example/demo/entity/Resident.java` | Hồ sơ cư dân, số căn hộ, vai trò và trạng thái cư trú | Căn hộ và cư dân | TV2 | TV1, TV3, TV4 | SHARED | JPA, hồ sơ, hóa đơn, thông báo | cao |
| 31 | `Backend/src/main/java/com/example/demo/entity/Bill.java` | Hóa đơn, số tiền, hạn, trạng thái, số căn hộ, mã đối soát và URL QR | Khoản thu và hóa đơn | TV3 | TV2, TV4 | SHARED | JPA, hồ sơ, thanh toán | cao |
| 32 | `Backend/src/main/java/com/example/demo/entity/ApartmentFeeUnit.java` | Đơn giá căn hộ, dịch vụ, gửi xe, điện/nước | Khoản thu và hóa đơn | TV3 | TV2 | SHARED | Luồng sinh phí dùng | cao |
| 33 | `Backend/src/main/java/com/example/demo/entity/ManualNotification.java` | Đợt gửi thông báo thủ công và người nhận | Thông báo dùng chung | TV5 | TV1, TV2 | SHARED | Có lớp lưu/đọc | vừa |
| 34 | `Backend/src/main/java/com/example/demo/entity/Notification.java` | Thông báo cư dân, trạng thái đọc và link đích | Thông báo dùng chung | TV5 | TV1, TV2, TV3, TV4 | SHARED | Admin gửi, nghiệp vụ bill ghi | cao |
| 35 | `Backend/src/main/java/com/example/demo/entity/ChangePasswordRequest.java` | Request đổi mật khẩu độc lập | Tài khoản và phân quyền | — | TV1 | LEGACY | UserController dùng lớp lồng cùng tên | thấp |
| 36 | `Backend/src/main/java/com/example/demo/enums/ApartmentStatus.java` | Enum trạng thái căn hộ dùng khi quản lý, lọc và sinh phí | Căn hộ và cư dân | TV2 | TV3 | SHARED | Model và API dùng | cao |
| 37 | `Backend/src/main/java/com/example/demo/enums/ApartmentType.java` | Enum loại căn hộ dùng khi quản lý, lọc và seed | Căn hộ và cư dân | TV2 | TV3 | SHARED | Model và API dùng | cao |
| 38 | `Backend/src/main/java/com/example/demo/enums/ResidentStatus.java` | Trạng thái thường trú/tạm trú/tạm vắng | Căn hộ và cư dân | TV2 | TV1 | SHARED | Dùng làm trường trạng thái | vừa |
| 39 | `Backend/src/main/java/com/example/demo/enums/BillStatus.java` | Enum trạng thái hóa đơn | Khoản thu và hóa đơn | TV3 | TV4 | SHARED | Trạng thái hiện có UNPAID, PAID | cao |
| 40 | `Backend/src/main/java/com/example/demo/enums/BillType.java` | Enum loại hóa đơn, có CONTRIBUTION | Khoản thu và hóa đơn | TV3 | TV4 | SHARED | Được model, DTO và bộ lọc dùng | cao |
| 41 | `Backend/src/main/java/com/example/demo/enums/PaymentStatus.java` | Enum thanh toán tham chiếu trong DTO đóng góp | Khoản thu và thanh toán | — | TV3, TV4 | LEGACY | Chưa thấy dùng trong luồng trả tiền | vừa |
| 42 | `Backend/src/main/java/com/example/demo/enums/Role.java` | Enum ADMIN/RESIDENT ở mô hình cư dân | Tài khoản và phân quyền | TV1 | TV2 | SHARED | User.role dùng chuỗi riêng | cao |
| 43 | `Backend/src/main/java/com/example/demo/exception/ApartmentNotFoundException.java` | Ngoại lệ riêng cho căn hộ không tồn tại | Căn hộ và cư dân | — | TV2 | LEGACY | Chưa thấy nơi ném | thấp |
| 44 | `Backend/src/main/java/com/example/demo/exception/GlobalExceptionHandler.java` | ControllerAdvice xử lý RuntimeException thành HTTP 500 | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Khai báo xử lý toàn cục | cao |
| 45 | `Backend/src/main/java/com/example/demo/repository/ApartmentRepository.java` | Truy vấn căn hộ theo số, ID, tầng và điều kiện lọc | Căn hộ và cư dân | TV2 | TV1, TV3, TV4 | SHARED | Nhiều service sử dụng | cao |
| 46 | `Backend/src/main/java/com/example/demo/repository/ResidentRepository.java` | Truy vấn cư dân theo ID, căn hộ và điều kiện lọc | Căn hộ và cư dân | TV2 | TV1, TV3, TV4 | SHARED | Nhiều service sử dụng | cao |
| 47 | `Backend/src/main/java/com/example/demo/repository/BillRepository.java` | Truy vấn, lọc và cập nhật hóa đơn, tìm theo hạn và mã tham chiếu | Khoản thu và hóa đơn | TV3 | TV2, TV4 | SHARED | BillService dùng | cao |
| 48 | `Backend/src/main/java/com/example/demo/repository/UserRepository.java` | Tra tài khoản cho login, OTP, validation, seed và quản trị | Tài khoản và phân quyền | TV1 | TV2, TV5 | SHARED | Có nối | cao |
| 49 | `Backend/src/main/java/com/example/demo/repository/ManualNotificationRepository.java` | Lưu và truy vấn các đợt gửi thông báo thủ công | Thông báo dùng chung | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có service sử dụng | cao |
| 50 | `Backend/src/main/java/com/example/demo/repository/NotificationRepository.java` | Truy vấn thông báo theo cư dân và trạng thái đọc | Thông báo dùng chung | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có service sử dụng | cao |
| 51 | `Backend/src/main/java/com/example/demo/repository/ApartmentFeeUnitRepository.java` | Truy cập bảng đơn giá | Khoản thu và hóa đơn | TV3 | — | OWNER | Service đơn giá sử dụng | vừa |
| 52 | `Backend/src/main/java/com/example/demo/security/HomeSecurity.java` | Chuỗi filter, CORS, BCrypt, session và quyền URL | Tài khoản và phân quyền | TV1 | TV2, TV3, TV4, TV5 | SHARED | Áp dụng toàn backend | cao |
| 53 | `Backend/src/main/java/com/example/demo/security/JwtAuthenticationFilter.java` | Đọc Bearer JWT và dựng SecurityContext | Tài khoản và phân quyền | TV1 | TV2, TV3, TV4, TV5 | SHARED | Gắn trong HomeSecurity | cao |
| 54 | `Backend/src/main/java/com/example/demo/service/CustomUserDetailsService.java` | Nạp tài khoản và quyền cho Spring Security | Tài khoản và phân quyền | TV1 | — | OWNER | Auth dùng | cao |
| 55 | `Backend/src/main/java/com/example/demo/service/JwtService.java` | Ký và đọc JWT | Tài khoản và phân quyền | TV1 | — | OWNER | Auth và filter dùng | cao |
| 56 | `Backend/src/main/java/com/example/demo/service/OTPService.java` | Lưu/xác minh OTP bằng Caffeine | Tài khoản và phân quyền | TV1 | — | OWNER | Auth gọi, còn khai báo Redis | cao |
| 57 | `Backend/src/main/java/com/example/demo/service/MailService.java` | Gửi OTP qua SMTP | Tài khoản và phân quyền | TV1 | — | OWNER | OTPService dùng | cao |
| 58 | `Backend/src/main/java/com/example/demo/service/UserService.java` | Tạo, sửa, kích hoạt, xóa, đổi mật khẩu và liên kết cư dân | Tài khoản và phân quyền | TV1 | TV2 | SHARED | Hai overload tạo có hành vi khác nhau | cao |
| 59 | `Backend/src/main/java/com/example/demo/service/ResidentService.java` | Đọc, sửa, xóa và lọc cư dân | Căn hộ và cư dân | TV2 | TV1, TV3, TV5 | SHARED | Có nối | cao |
| 60 | `Backend/src/main/java/com/example/demo/service/ApartmentService.java` | CRUD, lọc, đồng bộ cư dân và kích hoạt sinh phí | Căn hộ và cư dân | TV2 | TV1, TV3 | SHARED | Có nối sang BillService | cao |
| 61 | `Backend/src/main/java/com/example/demo/service/BillService.java` | CRUD, lọc, mã tham chiếu, QR, xác nhận tay, thông báo và nhắc hạn | Khoản thu và hóa đơn | TV3 | TV2, TV4, TV5 | SHARED | Đối soát tự động và lịch chạy còn thiếu | cao |
| 62 | `Backend/src/main/java/com/example/demo/service/ApartmentFeeUnitService.java` | Đọc/lưu đơn giá và tạo mặc định khi thiếu | Khoản thu và hóa đơn | TV3 | TV2 | SHARED | ApartmentService gọi, chưa có API đơn giá | cao |
| 63 | `Backend/src/main/java/com/example/demo/service/NotificationService.java` | Ghi và quản lý thông báo từng cư dân | Thông báo dùng chung | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối từ admin và bill | cao |
| 64 | `Backend/src/main/java/com/example/demo/service/ManualNotificationService.java` | Lưu và đọc bản ghi gửi thông báo thủ công | Thông báo dùng chung | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối từ admin và bill | cao |
| 65 | `Backend/src/main/java/com/example/demo/util/ExcelExportUtil.java` | Tạo workbook Excel | Xuất báo cáo | — | TV2, TV3, TV5 | LEGACY | Chưa thấy controller/service gọi | thấp |
| 66 | `Backend/src/main/java/com/example/demo/validation/ApartmentExists.java` | Constraint hoặc validator kiểm tra số căn hộ hay tập số căn hộ | Căn hộ và cư dân | TV2 | TV1, TV3 | SHARED | DTO tài khoản, cư dân và bill dùng | cao |
| 67 | `Backend/src/main/java/com/example/demo/validation/ApartmentExistsValidator.java` | Constraint hoặc validator kiểm tra số căn hộ hay tập số căn hộ | Căn hộ và cư dân | TV2 | TV1, TV3 | SHARED | DTO tài khoản, cư dân và bill dùng | cao |
| 68 | `Backend/src/main/java/com/example/demo/validation/ApartmentsExists.java` | Constraint hoặc validator kiểm tra số căn hộ hay tập số căn hộ | Căn hộ và cư dân | TV2 | TV1, TV3 | SHARED | DTO tài khoản, cư dân và bill dùng | cao |
| 69 | `Backend/src/main/java/com/example/demo/validation/ApartmentsExistsValidator.java` | Constraint hoặc validator kiểm tra số căn hộ hay tập số căn hộ | Căn hộ và cư dân | TV2 | TV1, TV3 | SHARED | DTO tài khoản, cư dân và bill dùng | cao |
| 70 | `Backend/src/main/java/com/example/demo/validation/ResidentBelongsToApartment.java` | Constraint hoặc validator kiểm tra cư dân thuộc căn hộ | Căn hộ và cư dân | — | TV2, TV3 | LEGACY | Chưa thấy gắn DTO đang dùng | vừa |
| 71 | `Backend/src/main/java/com/example/demo/validation/ResidentBelongsToApartmentValidator.java` | Constraint hoặc validator kiểm tra cư dân thuộc căn hộ | Căn hộ và cư dân | — | TV2, TV3 | LEGACY | Chưa thấy gắn DTO đang dùng | vừa |
| 72 | `Backend/src/main/java/com/example/demo/validation/UniqueEmail.java` | Constraint kiểm tra email trùng | Tài khoản và phân quyền | TV1 | — | OWNER | Gắn vào DTO tài khoản | vừa |
| 73 | `Backend/src/main/java/com/example/demo/validation/UniqueEmailValidator.java` | Validator kiểm tra email trùng qua dữ liệu cư dân | Tài khoản và phân quyền | TV1 | — | OWNER | Constraint email sử dụng | vừa |
| 74 | `Backend/src/main/java/com/example/demo/validation/UniqueName.java` | Constraint kiểm tra tên tài khoản trùng | Tài khoản và phân quyền | TV1 | — | OWNER | Gắn vào DTO tài khoản | vừa |
| 75 | `Backend/src/main/java/com/example/demo/validation/ValidPassword.java` | Constraint chính sách mật khẩu | Tài khoản và phân quyền | TV1 | — | OWNER | Gắn vào DTO tài khoản | vừa |
| 76 | `Backend/src/main/java/com/example/demo/validation/ValidPasswordValidator.java` | Validator chính sách mật khẩu qua Passay | Tài khoản và phân quyền | TV1 | — | OWNER | Thiếu resource Passay mà validator nạp | vừa |
| 77 | `Backend/src/main/java/com/example/demo/validation/UniqueNameValidator.java` | Tra tên qua UserRepository, được UniqueName và UniqueNumber tham chiếu | Tài khoản và phân quyền | TV1 | TV2 | SHARED | Cần rà binding số căn hộ | vừa |
| 78 | `Backend/src/main/java/com/example/demo/validation/UniqueNumber.java` | Constraint trùng số căn hộ trên ApartmentDTO | Căn hộ và cư dân | TV2 | TV1 | SHARED | Trỏ tới validator tên tài khoản | vừa |

## Cấu hình, kiểm thử và tài nguyên Backend

| STT | Đường dẫn file | Chức năng | Module | TV chính | Phối hợp | Phân loại | Trạng thái | Phụ thuộc |
|---:|---|---|---|---|---|---|---|---|
| 79 | `Backend/pom.xml` | Build Java 17, JPA/MySQL, Security/JWT, SMTP, validation, Redis/Caffeine, Thymeleaf, test và xuất tài liệu | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Cấu hình Maven hiện tại | cao |
| 80 | `Backend/mvnw` | Wrapper Unix/Windows và cấu hình phiên bản Maven tải về | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có cấu hình Maven 3.9.9 | cao |
| 81 | `Backend/mvnw.cmd` | Wrapper Unix/Windows và cấu hình phiên bản Maven tải về | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có cấu hình Maven 3.9.9 | cao |
| 82 | `Backend/.mvn/wrapper/maven-wrapper.properties` | Wrapper Unix/Windows và cấu hình phiên bản Maven tải về | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có cấu hình Maven 3.9.9 | cao |
| 83 | `Backend/Dockerfile` | Build nhiều stage, đóng gói và chạy JAR Java 17 | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Lệnh build Docker bỏ qua test | cao |
| 84 | `Backend/src/main/resources/application.properties` | Cổng, MySQL/JPA, session, SMTP, JWT và thiết lập SePay trong comment | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Cấu hình hiện tại | cao |
| 85 | `Backend/src/test/java/com/example/demo/DemoApplicationTests.java` | SpringBootTest contextLoads | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Một bài test khởi tạo context | cao |
| 86 | `Backend/.gitattributes` | Quy tắc LFS cho target hoặc ignore artifact/tool local | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Git đọc theo thư mục | vừa |
| 87 | `Backend/.gitignore` | Quy tắc LFS cho target hoặc ignore artifact/tool local | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Git đọc theo thư mục | vừa |
| 88 | `Backend/src/main/App.js` | React mẫu CRUD /users | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài entry React chính | thấp |
| 89 | `Backend/src/main/resources/static/css/style.css` | CSS của lớp giao diện cũ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy luồng chính tham chiếu | thấp |
| 90 | `Backend/image/anh1.png` | Ảnh ngoài runtime resources | Tài nguyên chưa xác định | — | — | UNASSIGNED | Chưa xác định nơi dùng | thấp |
| 91 | `Backend/image/anh2.png` | Ảnh ngoài runtime resources | Tài nguyên chưa xác định | — | — | UNASSIGNED | Chưa xác định nơi dùng | thấp |
| 92 | `Backend/image/anh3.png` | Ảnh ngoài runtime resources | Tài nguyên chưa xác định | — | — | UNASSIGNED | Chưa xác định nơi dùng | thấp |
| 93 | `Backend/src/main/resources/fonts/VietFontsWeb1_ttf.zip` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 94 | `Backend/src/main/resources/fonts/license.txt` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 95 | `Backend/src/main/resources/fonts/readme.txt` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 96 | `Backend/src/main/resources/fonts/vuArial.ttf` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 97 | `Backend/src/main/resources/fonts/vuArialBold.ttf` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 98 | `Backend/src/main/resources/fonts/vuArialBoldItalic.ttf` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 99 | `Backend/src/main/resources/fonts/vuArialItalic.ttf` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 100 | `Backend/src/main/resources/fonts/vuTimes.ttf` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 101 | `Backend/src/main/resources/fonts/vuTimesBold.ttf` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 102 | `Backend/src/main/resources/fonts/vuTimesBoldItalic.ttf` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 103 | `Backend/src/main/resources/fonts/vuTimesItalic.ttf` | Gói font Việt, giấy phép hoặc tài liệu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy loader nghiệp vụ | thấp |
| 104 | `Backend/src/main/resources/templates/admin-confirm.html` | HTML cũ cho quản trị, đăng nhập, hồ sơ và đổi mật khẩu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy controller trả tên view tương ứng | thấp |
| 105 | `Backend/src/main/resources/templates/admin-home.html` | HTML cũ cho quản trị, đăng nhập, hồ sơ và đổi mật khẩu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy controller trả tên view tương ứng | thấp |
| 106 | `Backend/src/main/resources/templates/admin/home.html` | HTML cũ cho quản trị, đăng nhập, hồ sơ và đổi mật khẩu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy controller trả tên view tương ứng | thấp |
| 107 | `Backend/src/main/resources/templates/change-password.html` | HTML cũ cho quản trị, đăng nhập, hồ sơ và đổi mật khẩu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy controller trả tên view tương ứng | thấp |
| 108 | `Backend/src/main/resources/templates/home.html` | HTML cũ cho quản trị, đăng nhập, hồ sơ và đổi mật khẩu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy controller trả tên view tương ứng | thấp |
| 109 | `Backend/src/main/resources/templates/login.html` | HTML cũ cho quản trị, đăng nhập, hồ sơ và đổi mật khẩu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy controller trả tên view tương ứng | thấp |
| 110 | `Backend/src/main/resources/templates/register.html` | HTML cũ cho quản trị, đăng nhập, hồ sơ và đổi mật khẩu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy controller trả tên view tương ứng | thấp |
| 111 | `Backend/src/main/resources/templates/user-home.html` | HTML cũ cho quản trị, đăng nhập, hồ sơ và đổi mật khẩu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy controller trả tên view tương ứng | thấp |
| 112 | `Backend/src/main/resources/templates/application-chat.html` | Demo Mazer về ứng dụng hoặc xác thực | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Tham chiếu asset mẫu | thấp |
| 113 | `Backend/src/main/resources/templates/application-checkout.html` | Demo Mazer về ứng dụng hoặc xác thực | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Tham chiếu asset mẫu | thấp |
| 114 | `Backend/src/main/resources/templates/application-email.html` | Demo Mazer về ứng dụng hoặc xác thực | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Tham chiếu asset mẫu | thấp |
| 115 | `Backend/src/main/resources/templates/application-gallery.html` | Demo Mazer về ứng dụng hoặc xác thực | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Tham chiếu asset mẫu | thấp |
| 116 | `Backend/src/main/resources/templates/auth-forgot-password.html` | Demo Mazer về ứng dụng hoặc xác thực | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Tham chiếu asset mẫu | thấp |
| 117 | `Backend/src/main/resources/templates/auth-login.html` | Demo Mazer về ứng dụng hoặc xác thực | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Tham chiếu asset mẫu | thấp |
| 118 | `Backend/src/main/resources/templates/auth-register.html` | Demo Mazer về ứng dụng hoặc xác thực | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Tham chiếu asset mẫu | thấp |
| 119 | `Backend/src/main/resources/templates/component-accordion.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 120 | `Backend/src/main/resources/templates/component-alert.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 121 | `Backend/src/main/resources/templates/component-badge.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 122 | `Backend/src/main/resources/templates/component-breadcrumb.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 123 | `Backend/src/main/resources/templates/component-button.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 124 | `Backend/src/main/resources/templates/component-card.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 125 | `Backend/src/main/resources/templates/component-carousel.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 126 | `Backend/src/main/resources/templates/component-collapse.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 127 | `Backend/src/main/resources/templates/component-dropdown.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 128 | `Backend/src/main/resources/templates/component-list-group.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 129 | `Backend/src/main/resources/templates/component-modal.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 130 | `Backend/src/main/resources/templates/component-navs.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 131 | `Backend/src/main/resources/templates/component-pagination.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 132 | `Backend/src/main/resources/templates/component-progress.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 133 | `Backend/src/main/resources/templates/component-spinner.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 134 | `Backend/src/main/resources/templates/component-toasts.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 135 | `Backend/src/main/resources/templates/component-tooltip.html` | Trang demo từng component Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy view nghiệp vụ dùng | thấp |
| 136 | `Backend/src/main/resources/templates/error-403.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 137 | `Backend/src/main/resources/templates/error-404.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 138 | `Backend/src/main/resources/templates/error-500.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 139 | `Backend/src/main/resources/templates/extra-component-avatar.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 140 | `Backend/src/main/resources/templates/extra-component-date-picker.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 141 | `Backend/src/main/resources/templates/extra-component-divider.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 142 | `Backend/src/main/resources/templates/extra-component-rating.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 143 | `Backend/src/main/resources/templates/extra-component-sweetalert.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 144 | `Backend/src/main/resources/templates/extra-component-toastify.html` | Trang lỗi hoặc demo component bổ sung | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy mapping trả view này | thấp |
| 145 | `Backend/src/main/resources/templates/form-editor-ckeditor.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 146 | `Backend/src/main/resources/templates/form-editor-quill.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 147 | `Backend/src/main/resources/templates/form-editor-summernote.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 148 | `Backend/src/main/resources/templates/form-editor-tinymce.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 149 | `Backend/src/main/resources/templates/form-element-checkbox.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 150 | `Backend/src/main/resources/templates/form-element-input-group.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 151 | `Backend/src/main/resources/templates/form-element-input.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 152 | `Backend/src/main/resources/templates/form-element-radio.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 153 | `Backend/src/main/resources/templates/form-element-select.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 154 | `Backend/src/main/resources/templates/form-element-textarea.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 155 | `Backend/src/main/resources/templates/form-layout.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 156 | `Backend/src/main/resources/templates/form-validation-parsley.html` | Demo trình soạn thảo, form hoặc validation Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dùng tài nguyên mẫu | thấp |
| 157 | `Backend/src/main/resources/templates/index.html` | Tổng quan, manifest hoặc layout mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy entry nghiệp vụ phục vụ mẫu | thấp |
| 158 | `Backend/src/main/resources/templates/manifest.json` | Tổng quan, manifest hoặc layout mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy entry nghiệp vụ phục vụ mẫu | thấp |
| 159 | `Backend/src/main/resources/templates/layout-default.html` | Tổng quan, manifest hoặc layout mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy entry nghiệp vụ phục vụ mẫu | thấp |
| 160 | `Backend/src/main/resources/templates/layout-horizontal.html` | Tổng quan, manifest hoặc layout mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy entry nghiệp vụ phục vụ mẫu | thấp |
| 161 | `Backend/src/main/resources/templates/layout-rtl-backup.html` | Tổng quan, manifest hoặc layout mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy entry nghiệp vụ phục vụ mẫu | thấp |
| 162 | `Backend/src/main/resources/templates/layout-rtl.html` | Tổng quan, manifest hoặc layout mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy entry nghiệp vụ phục vụ mẫu | thấp |
| 163 | `Backend/src/main/resources/templates/layout-vertical-1-column.html` | Tổng quan, manifest hoặc layout mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy entry nghiệp vụ phục vụ mẫu | thấp |
| 164 | `Backend/src/main/resources/templates/layout-vertical-navbar.html` | Tổng quan, manifest hoặc layout mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy entry nghiệp vụ phục vụ mẫu | thấp |
| 165 | `Backend/src/main/resources/templates/table-datatable-jquery.html` | Demo bảng Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy luồng BlueMoon dùng | thấp |
| 166 | `Backend/src/main/resources/templates/table-datatable.html` | Demo bảng Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy luồng BlueMoon dùng | thấp |
| 167 | `Backend/src/main/resources/templates/table.html` | Demo bảng Mazer | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy luồng BlueMoon dùng | thấp |
| 168 | `Backend/src/main/resources/templates/ui-chart-apexcharts.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 169 | `Backend/src/main/resources/templates/ui-chart-chartjs.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 170 | `Backend/src/main/resources/templates/ui-file-uploader.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 171 | `Backend/src/main/resources/templates/ui-icons-bootstrap-icons.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 172 | `Backend/src/main/resources/templates/ui-icons-dripicons.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 173 | `Backend/src/main/resources/templates/ui-icons-fontawesome.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 174 | `Backend/src/main/resources/templates/ui-map-google-map.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 175 | `Backend/src/main/resources/templates/ui-map-jsvectormap.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 176 | `Backend/src/main/resources/templates/ui-multi-level-menu.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 177 | `Backend/src/main/resources/templates/ui-widgets-chatbox.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 178 | `Backend/src/main/resources/templates/ui-widgets-pricing.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |
| 179 | `Backend/src/main/resources/templates/ui-widgets-todolist.html` | Demo biểu đồ, upload, icon, bản đồ, menu hoặc widget | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Dữ liệu mẫu | thấp |

## Frontend hiện hành và phần nghiệp vụ đang phát triển

| STT | Đường dẫn file | Chức năng | Module | TV chính | Phối hợp | Phân loại | Trạng thái | Phụ thuộc |
|---:|---|---|---|---|---|---|---|---|
| 180 | `FrontEnd/src/index.js` | Điểm vào React, dựng BrowserRouter và App | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | cao |
| 181 | `FrontEnd/src/App.js` | ChakraProvider, router cấp cao và layout auth/admin/user/RTL | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | cao |
| 182 | `FrontEnd/src/routes.js` | Khai báo route và liên kết menu auth/admin/user | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | cao |
| 183 | `FrontEnd/src/services/apiConfig.js` | Axios instance, base URL, Bearer và xử lý lỗi | Tích hợp và tài liệu | TV5 | TV1, TV3, TV4 | SHARED | Hai view tiện ích dùng, còn dòng log Bearer | cao |
| 184 | `FrontEnd/src/authguard/AuthGuard.js` | Kiểm tra JWT hiện diện và hạn dùng | Tài khoản và phân quyền | TV1 | TV5 | SHARED | Gắn admin/user, chưa kiểm tra role theo route | cao |
| 185 | `FrontEnd/src/layouts/admin/index.js` | Layout admin/cư dân và trạng thái sidebar | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | cao |
| 186 | `FrontEnd/src/layouts/user/index.js` | Layout admin/cư dân và trạng thái sidebar | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | cao |
| 187 | `FrontEnd/src/contexts/SidebarContext.js` | Context chia sẻ trạng thái sidebar | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | cao |
| 188 | `FrontEnd/src/layouts/auth/index.js` | Router hoặc khung các trang xác thực | Tài khoản và phân quyền | TV1 | TV5 | SHARED | Có nối | vừa |
| 189 | `FrontEnd/src/layouts/auth/Default.js` | Router hoặc khung các trang xác thực | Tài khoản và phân quyền | TV1 | TV5 | SHARED | Có nối | vừa |
| 190 | `FrontEnd/src/layouts/rtl/index.js` | Khung phải-sang-trái, provider hoặc navbar RTL | Tích hợp và tài liệu | TV5 | TV1 | SHARED | App.js còn gắn layout | vừa |
| 191 | `FrontEnd/src/components/rtlProvider/RtlProvider.js` | Khung phải-sang-trái, provider hoặc navbar RTL | Tích hợp và tài liệu | TV5 | TV1 | SHARED | App.js còn gắn layout | vừa |
| 192 | `FrontEnd/src/components/navbar/NavbarRTL.js` | Khung phải-sang-trái, provider hoặc navbar RTL | Tích hợp và tài liệu | TV5 | TV1 | SHARED | App.js còn gắn layout | vừa |
| 193 | `FrontEnd/src/components/navbar/NavbarAdmin.js` | Navbar được layout admin và user dùng | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối, API đọc thông báo còn thiếu | cao |
| 194 | `FrontEnd/src/components/navbar/NavbarLinksAdmin.js` | Menu hồ sơ, đăng xuất, tìm kiếm và lời gọi thông báo của navbar | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối, API đọc thông báo còn thiếu | cao |
| 195 | `FrontEnd/src/components/navbar/searchBar/SearchBar.js` | Ô tìm kiếm dùng từ navbar | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối, API đọc thông báo còn thiếu | cao |
| 196 | `FrontEnd/src/components/sidebar/Sidebar.js` | Sidebar responsive, thương hiệu, menu từ route hoặc thẻ phụ | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Layout render | cao |
| 197 | `FrontEnd/src/components/sidebar/components/Brand.js` | Sidebar responsive, thương hiệu, menu từ route hoặc thẻ phụ | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Layout render | cao |
| 198 | `FrontEnd/src/components/sidebar/components/Content.js` | Sidebar responsive, thương hiệu, menu từ route hoặc thẻ phụ | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Layout render | cao |
| 199 | `FrontEnd/src/components/sidebar/components/Links.js` | Sidebar responsive, thương hiệu, menu từ route hoặc thẻ phụ | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Layout render | cao |
| 200 | `FrontEnd/src/components/sidebar/components/SidebarCard.js` | Sidebar responsive, thương hiệu, menu từ route hoặc thẻ phụ | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Layout render | cao |
| 201 | `FrontEnd/src/components/footer/FooterAdmin.js` | Footer, cuộn, icon, đường phân cách, thẻ hoặc menu bảng dùng chung | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | vừa |
| 202 | `FrontEnd/src/components/scrollbar/Scrollbar.js` | Footer, cuộn, icon, đường phân cách, thẻ hoặc menu bảng dùng chung | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | vừa |
| 203 | `FrontEnd/src/components/icons/Icons.js` | Footer, cuộn, icon, đường phân cách, thẻ hoặc menu bảng dùng chung | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | vừa |
| 204 | `FrontEnd/src/components/separator/Separator.jsx` | Footer, cuộn, icon, đường phân cách, thẻ hoặc menu bảng dùng chung | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | vừa |
| 205 | `FrontEnd/src/components/card/Card.js` | Footer, cuộn, icon, đường phân cách, thẻ hoặc menu bảng dùng chung | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | vừa |
| 206 | `FrontEnd/src/components/menu/TableMenu.js` | Footer, cuộn, icon, đường phân cách, thẻ hoặc menu bảng dùng chung | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có nối | vừa |
| 207 | `FrontEnd/src/components/fixedPlugin/FixedPlugin.js` | Điều khiển giao diện hoặc footer khu vực auth | Tích hợp và tài liệu | TV5 | TV1 | SHARED | Khung auth dùng | vừa |
| 208 | `FrontEnd/src/components/footer/FooterAuth.js` | Điều khiển giao diện hoặc footer khu vực auth | Tích hợp và tài liệu | TV5 | TV1 | SHARED | Khung auth dùng | vừa |
| 209 | `FrontEnd/src/assets/css/App.css` | CSS global React | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Điểm vào import | cao |
| 210 | `FrontEnd/src/theme/theme.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 211 | `FrontEnd/src/theme/styles.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 212 | `FrontEnd/src/theme/foundations/breakpoints.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 213 | `FrontEnd/src/theme/additions/card/card.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 214 | `FrontEnd/src/theme/components/badge.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 215 | `FrontEnd/src/theme/components/button.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 216 | `FrontEnd/src/theme/components/input.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 217 | `FrontEnd/src/theme/components/link.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 218 | `FrontEnd/src/theme/components/progress.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 219 | `FrontEnd/src/theme/components/slider.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 220 | `FrontEnd/src/theme/components/switch.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 221 | `FrontEnd/src/theme/components/textarea.js` | Theme Chakra, global style, breakpoint, Card hoặc cấu hình control | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Nối qua theme.js | cao |
| 222 | `FrontEnd/src/assets/img/auth/auth.png` | Ảnh auth hoặc banner/avatar cho hai hồ sơ | Tài khoản và phân quyền | TV1 | — | OWNER | Có import | thấp |
| 223 | `FrontEnd/src/assets/img/auth/banner.png` | Ảnh auth hoặc banner/avatar cho hai hồ sơ | Tài khoản và phân quyền | TV1 | — | OWNER | Có import | thấp |
| 224 | `FrontEnd/src/assets/img/avatars/avatarSimmmple.png` | Ảnh auth hoặc banner/avatar cho hai hồ sơ | Tài khoản và phân quyền | TV1 | — | OWNER | Có import | thấp |
| 225 | `FrontEnd/src/assets/img/layout/Navbar.png` | Ảnh navbar/sidebar hoặc tiện ích trang chủ | Tích hợp và tài liệu | TV5 | — | OWNER | Có import | thấp |
| 226 | `FrontEnd/src/assets/img/layout/logoWhite.png` | Ảnh navbar/sidebar hoặc tiện ích trang chủ | Tích hợp và tài liệu | TV5 | — | OWNER | Có import | thấp |
| 227 | `FrontEnd/src/assets/img/play.jpg` | Ảnh navbar/sidebar hoặc tiện ích trang chủ | Tích hợp và tài liệu | TV5 | — | OWNER | Có import | thấp |
| 228 | `FrontEnd/src/assets/img/gym.jpg` | Ảnh navbar/sidebar hoặc tiện ích trang chủ | Tích hợp và tài liệu | TV5 | — | OWNER | Có import | thấp |
| 229 | `FrontEnd/src/assets/img/pool.jpg` | Ảnh navbar/sidebar hoặc tiện ích trang chủ | Tích hợp và tài liệu | TV5 | — | OWNER | Có import | thấp |
| 230 | `FrontEnd/src/views/admin/homepage/index.jsx` | Trang chủ giới thiệu và sự kiện | Tích hợp và tài liệu | TV5 | — | OWNER | Có route, sự kiện tĩnh | thấp |
| 231 | `FrontEnd/src/views/user/homepage/index.jsx` | Trang chủ giới thiệu và sự kiện | Tích hợp và tài liệu | TV5 | — | OWNER | Có route, sự kiện tĩnh | thấp |
| 232 | `FrontEnd/src/views/auth/signIn/index.jsx` | Trang đăng nhập, đăng ký, OTP đăng ký, yêu cầu hoặc xác minh OTP đặt lại | Tài khoản và phân quyền | TV1 | — | OWNER | Có route và lời gọi API | cao |
| 233 | `FrontEnd/src/views/auth/signUp/index.jsx` | Trang đăng nhập, đăng ký, OTP đăng ký, yêu cầu hoặc xác minh OTP đặt lại | Tài khoản và phân quyền | TV1 | — | OWNER | Có route và lời gọi API | cao |
| 234 | `FrontEnd/src/views/auth/verify/index.jsx` | Trang đăng nhập, đăng ký, OTP đăng ký, yêu cầu hoặc xác minh OTP đặt lại | Tài khoản và phân quyền | TV1 | — | OWNER | Có route và lời gọi API | cao |
| 235 | `FrontEnd/src/views/auth/forgotPassword/index.jsx` | Trang đăng nhập, đăng ký, OTP đăng ký, yêu cầu hoặc xác minh OTP đặt lại | Tài khoản và phân quyền | TV1 | — | OWNER | Có route và lời gọi API | cao |
| 236 | `FrontEnd/src/views/auth/verifyForgot/index.jsx` | Trang đăng nhập, đăng ký, OTP đăng ký, yêu cầu hoặc xác minh OTP đặt lại | Tài khoản và phân quyền | TV1 | — | OWNER | Có route và lời gọi API | cao |
| 237 | `FrontEnd/src/views/admin/apartment/index.jsx` | Trang, form, bảng, cột hoặc bộ lọc quản lý căn hộ | Căn hộ và cư dân | TV2 | — | OWNER | Có route, phần xuất file thiếu API | cao |
| 238 | `FrontEnd/src/views/admin/apartment/ApartmentModal.js` | Trang, form, bảng, cột hoặc bộ lọc quản lý căn hộ | Căn hộ và cư dân | TV2 | — | OWNER | Có route, phần xuất file thiếu API | cao |
| 239 | `FrontEnd/src/views/admin/apartment/ApartmentTable.js` | Trang, form, bảng, cột hoặc bộ lọc quản lý căn hộ | Căn hộ và cư dân | TV2 | — | OWNER | Có route, phần xuất file thiếu API | cao |
| 240 | `FrontEnd/src/views/admin/apartment/ColumnsData.js` | Trang, form, bảng, cột hoặc bộ lọc quản lý căn hộ | Căn hộ và cư dân | TV2 | — | OWNER | Có route, phần xuất file thiếu API | cao |
| 241 | `FrontEnd/src/views/admin/apartment/FilterModal.js` | Trang, form, bảng, cột hoặc bộ lọc quản lý căn hộ | Căn hộ và cư dân | TV2 | — | OWNER | Có route, phần xuất file thiếu API | cao |
| 242 | `FrontEnd/src/views/admin/dataTables/components/AppartmentIconButton.js` | Nút thao tác/xóa căn hộ | Căn hộ và cư dân | TV2 | — | OWNER | Bảng căn hộ hiện hành import | cao |
| 243 | `FrontEnd/src/views/admin/dataTables/components/UserListModal.js` | Modal danh sách cư dân được bảng căn hộ import | Căn hộ và cư dân | TV2 | — | OWNER | Bảng căn hộ hiện hành import | cao |
| 244 | `FrontEnd/src/views/admin/user/index.jsx` | Trang Resident Management, cột kết hợp hoặc bộ lọc cư dân–tài khoản | Căn hộ và cư dân | TV2 | TV1 | SHARED | Có route và API lọc | cao |
| 245 | `FrontEnd/src/views/admin/user/ColumnsData.js` | Trang Resident Management, cột kết hợp hoặc bộ lọc cư dân–tài khoản | Căn hộ và cư dân | TV2 | TV1 | SHARED | Có route và API lọc | cao |
| 246 | `FrontEnd/src/views/admin/user/FilterModal.js` | Trang Resident Management, cột kết hợp hoặc bộ lọc cư dân–tài khoản | Căn hộ và cư dân | TV2 | TV1 | SHARED | Có route và API lọc | cao |
| 247 | `FrontEnd/src/views/admin/user/IconButton.js` | Nút thao tác, form hoặc bảng tài khoản–cư dân, gồm kích hoạt/xóa/thông báo | Tài khoản và phân quyền | TV1 | TV2, TV5 | SHARED | Có nối, vài API phụ thiếu | cao |
| 248 | `FrontEnd/src/views/admin/user/UserModal.js` | Nút thao tác, form hoặc bảng tài khoản–cư dân, gồm kích hoạt/xóa/thông báo | Tài khoản và phân quyền | TV1 | TV2, TV5 | SHARED | Có nối, vài API phụ thiếu | cao |
| 249 | `FrontEnd/src/views/admin/user/UserTable.js` | Nút thao tác, form hoặc bảng tài khoản–cư dân, gồm kích hoạt/xóa/thông báo | Tài khoản và phân quyền | TV1 | TV2, TV5 | SHARED | Có nối, vài API phụ thiếu | cao |
| 250 | `FrontEnd/src/views/admin/user/NotifModal.js` | Chọn cư dân và gửi nội dung tới API thông báo | Thông báo dùng chung | TV5 | TV1, TV2 | SHARED | Có lời gọi, fallback cổng khác backend | cao |
| 251 | `FrontEnd/src/views/admin/bill/index.jsx` | Trang hóa đơn, form CRUD, cột hoặc bộ lọc | Khoản thu và hóa đơn | TV3 | — | OWNER | Có route và API | cao |
| 252 | `FrontEnd/src/views/admin/bill/BillModal.js` | Trang hóa đơn, form CRUD, cột hoặc bộ lọc | Khoản thu và hóa đơn | TV3 | — | OWNER | Có route và API | cao |
| 253 | `FrontEnd/src/views/admin/bill/ColumnsData.js` | Trang hóa đơn, form CRUD, cột hoặc bộ lọc | Khoản thu và hóa đơn | TV3 | — | OWNER | Có route và API | cao |
| 254 | `FrontEnd/src/views/admin/bill/FilterModal.js` | Trang hóa đơn, form CRUD, cột hoặc bộ lọc | Khoản thu và hóa đơn | TV3 | — | OWNER | Có route và API | cao |
| 255 | `FrontEnd/src/views/admin/bill/BillTable.js` | Bảng hoặc nút CRUD, xác nhận tay và xử lý theo lô | Khoản thu và hóa đơn | TV3 | TV4 | SHARED | Có nối, API cập nhật theo lô còn thiếu | cao |
| 256 | `FrontEnd/src/views/admin/bill/IconButton.js` | Bảng hoặc nút CRUD, xác nhận tay và xử lý theo lô | Khoản thu và hóa đơn | TV3 | TV4 | SHARED | Có nối, API cập nhật theo lô còn thiếu | cao |
| 257 | `FrontEnd/src/views/admin/utilities/BatchBillCreation.jsx` | Màn hình tạo hóa đơn theo lô | Khoản thu và hóa đơn | TV3 | TV2, TV5 | OWNER | Chưa gắn route, có API đích còn thiếu | cao |
| 258 | `FrontEnd/src/views/admin/utilities/UtilityBillsCreation.jsx` | Màn hình tính/sinh hóa đơn điện nước | Khoản thu và hóa đơn | TV3 | TV2, TV5 | OWNER | Chưa gắn route, có API đích còn thiếu | cao |
| 259 | `FrontEnd/src/views/user/payment/index.jsx` | Chọn căn hộ và lấy danh sách hóa đơn theo căn hộ | Thanh toán và thống kê | TV4 | TV2, TV3 | OWNER | Đọc bill có mapping, modal giữ chỗ | cao |
| 260 | `FrontEnd/src/views/user/payment/ColumnsTable.js` | Bảng hóa đơn, mở modal và handler thanh toán chưa nối | Thanh toán và thống kê | TV4 | TV2, TV3 | OWNER | Đọc bill có mapping, modal giữ chỗ | cao |
| 261 | `FrontEnd/src/views/user/payment/columnsData.js` | Định nghĩa cột bảng hóa đơn thanh toán | Thanh toán và thống kê | TV4 | TV2, TV3 | OWNER | Đọc bill có mapping, modal giữ chỗ | cao |
| 262 | `FrontEnd/src/views/user/payment/PaymentModal.js` | Modal thanh toán giữ chỗ | Thanh toán và thống kê | TV4 | TV2, TV3 | OWNER | Đọc bill có mapping, modal giữ chỗ | cao |
| 263 | `FrontEnd/src/views/admin/profile/index.jsx` | Trang hồ sơ hoặc khối thông tin và đổi mật khẩu dùng chung | Tài khoản và phân quyền | TV1 | TV2 | SHARED | Hai route dùng General phía user | cao |
| 264 | `FrontEnd/src/views/user/profile/index.jsx` | Trang hồ sơ hoặc khối thông tin và đổi mật khẩu dùng chung | Tài khoản và phân quyền | TV1 | TV2 | SHARED | Hai route dùng General phía user | cao |
| 265 | `FrontEnd/src/views/user/profile/components/General.js` | Trang hồ sơ hoặc khối thông tin và đổi mật khẩu dùng chung | Tài khoản và phân quyền | TV1 | TV2 | SHARED | Hai route dùng General phía user | cao |
| 266 | `FrontEnd/src/views/admin/profile/components/Banner.js` | Banner, thẻ thông tin hoặc modal đổi mật khẩu | Tài khoản và phân quyền | TV1 | — | OWNER | Các view hồ sơ dùng | vừa |
| 267 | `FrontEnd/src/views/admin/profile/components/Information.js` | Banner, thẻ thông tin hoặc modal đổi mật khẩu | Tài khoản và phân quyền | TV1 | — | OWNER | Các view hồ sơ dùng | vừa |
| 268 | `FrontEnd/src/views/user/profile/components/ChangePassModal.js` | Banner, thẻ thông tin hoặc modal đổi mật khẩu | Tài khoản và phân quyền | TV1 | — | OWNER | Các view hồ sơ dùng | vừa |
| 269 | `FrontEnd/src/views/admin/profile/components/ApartmentList.js` | Đọc danh sách/chi tiết căn hộ và mở modal cư dân/hóa đơn | Căn hộ và cư dân | TV2 | TV1, TV3, TV4 | SHARED | Hai bản dùng cùng contract | cao |
| 270 | `FrontEnd/src/views/user/profile/components/ApartmentList.js` | Đọc danh sách/chi tiết căn hộ và mở modal cư dân/hóa đơn | Căn hộ và cư dân | TV2 | TV1, TV3, TV4 | SHARED | Hai bản dùng cùng contract | cao |
| 271 | `FrontEnd/src/views/admin/profile/components/ApartmentDetailModal.js` | Chi tiết căn hộ hoặc danh sách cư dân trong hồ sơ | Căn hộ và cư dân | TV2 | TV1 | OWNER | Có nối | vừa |
| 272 | `FrontEnd/src/views/admin/profile/components/UserListModal.js` | Chi tiết căn hộ hoặc danh sách cư dân trong hồ sơ | Căn hộ và cư dân | TV2 | TV1 | OWNER | Có nối | vừa |
| 273 | `FrontEnd/src/views/user/profile/components/ApartmentDetailModal.js` | Chi tiết căn hộ hoặc danh sách cư dân trong hồ sơ | Căn hộ và cư dân | TV2 | TV1 | OWNER | Có nối | vừa |
| 274 | `FrontEnd/src/views/user/profile/components/UserListModal.js` | Chi tiết căn hộ hoặc danh sách cư dân trong hồ sơ | Căn hộ và cư dân | TV2 | TV1 | OWNER | Có nối | vừa |
| 275 | `FrontEnd/src/views/admin/profile/components/BillListModal.js` | Hiển thị hóa đơn trong hồ sơ căn hộ | Khoản thu và hóa đơn | TV3 | TV2, TV4 | SHARED | Dùng dữ liệu chi tiết căn hộ | cao |
| 276 | `FrontEnd/src/views/user/profile/components/BillListModal.js` | Hiển thị hóa đơn trong hồ sơ căn hộ | Khoản thu và hóa đơn | TV3 | TV2, TV4 | SHARED | Dùng dữ liệu chi tiết căn hộ | cao |
| 277 | `FrontEnd/package.json` | Dependency, lockfile, URL backend, alias src, định dạng hoặc Git | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | .env thật lưu local và bị ignore | cao |
| 278 | `FrontEnd/package-lock.json` | Dependency, lockfile, URL backend, alias src, định dạng hoặc Git | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | .env thật lưu local và bị ignore | cao |
| 279 | `FrontEnd/.env.example` | Dependency, lockfile, URL backend, alias src, định dạng hoặc Git | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | .env thật lưu local và bị ignore | cao |
| 280 | `FrontEnd/.env` | Dependency, lockfile, URL backend, alias src, định dạng hoặc Git | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | .env thật lưu local và bị ignore | cao |
| 281 | `FrontEnd/jsconfig.json` | Dependency, lockfile, URL backend, alias src, định dạng hoặc Git | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | .env thật lưu local và bị ignore | cao |
| 282 | `FrontEnd/prettier.config.js` | Dependency, lockfile, URL backend, alias src, định dạng hoặc Git | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | .env thật lưu local và bị ignore | cao |
| 283 | `FrontEnd/.gitattributes` | Dependency, lockfile, URL backend, alias src, định dạng hoặc Git | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | .env thật lưu local và bị ignore | cao |
| 284 | `FrontEnd/.gitignore` | Dependency, lockfile, URL backend, alias src, định dạng hoặc Git | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | .env thật lưu local và bị ignore | cao |
| 285 | `FrontEnd/public/index.html` | Vỏ HTML, metadata, crawler hoặc favicon | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | CRA dùng, còn metadata mẫu | vừa |
| 286 | `FrontEnd/public/manifest.json` | Metadata khởi chạy của frontend | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | CRA dùng, còn metadata mẫu | vừa |
| 287 | `FrontEnd/public/robots.txt` | Quy tắc crawler của frontend | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | CRA dùng, còn metadata mẫu | vừa |
| 288 | `FrontEnd/public/favicon.ico` | Favicon được HTML/manifest tham chiếu | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | CRA dùng, còn metadata mẫu | vừa |
| 289 | `FrontEnd/LICENSE` | Giấy phép template frontend | Tích hợp và tài liệu | TV5 | — | OWNER | Có giấy phép | thấp |

## Frontend mẫu, bản cũ và file ngoài hai ứng dụng

| STT | Đường dẫn file | Chức năng | Module | TV chính | Phối hợp | Phân loại | Trạng thái | Phụ thuộc |
|---:|---|---|---|---|---|---|---|---|
| 290 | `FrontEnd/README.md` | Tài liệu hoặc lịch sử Horizon UI | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Nội dung template | thấp |
| 291 | `FrontEnd/CHANGELOG.md` | Tài liệu hoặc lịch sử Horizon UI | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Nội dung template | thấp |
| 292 | `FrontEnd/src/views/admin/user/te.js` | CRUD thử nghiệm gọi /users | Mẫu hoặc giao diện cũ | — | TV1, TV2, TV3 | LEGACY | te.js chưa thấy import. Modal có JSX, chưa thấy đường mở từ bảng | vừa |
| 293 | `FrontEnd/src/views/admin/bill/UserListModal.js` | Modal cư dân trong bảng bill | Mẫu hoặc giao diện cũ | — | TV1, TV2, TV3 | LEGACY | te.js chưa thấy import. Modal có JSX, chưa thấy đường mở từ bảng | vừa |
| 294 | `FrontEnd/src/views/admin/dataTables/index.jsx` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 295 | `FrontEnd/src/views/admin/dataTables/components/AppartmentModal.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 296 | `FrontEnd/src/views/admin/dataTables/components/AppartmentTable.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 297 | `FrontEnd/src/views/admin/dataTables/components/BillIconButton.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 298 | `FrontEnd/src/views/admin/dataTables/components/BillModal.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 299 | `FrontEnd/src/views/admin/dataTables/components/BillTable.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 300 | `FrontEnd/src/views/admin/dataTables/components/CheckTable.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 301 | `FrontEnd/src/views/admin/dataTables/components/ColumnsTable.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 302 | `FrontEnd/src/views/admin/dataTables/components/ComplexTable.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 303 | `FrontEnd/src/views/admin/dataTables/components/DevelopmentTable.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 304 | `FrontEnd/src/views/admin/dataTables/components/IconButton.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 305 | `FrontEnd/src/views/admin/dataTables/components/ModifiedApartmentModal.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 306 | `FrontEnd/src/views/admin/dataTables/components/ModifiedBillModal.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 307 | `FrontEnd/src/views/admin/dataTables/components/ModifiedUserModal.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 308 | `FrontEnd/src/views/admin/dataTables/components/ResidentsTable.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 309 | `FrontEnd/src/views/admin/dataTables/components/UserModal.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 310 | `FrontEnd/src/views/admin/dataTables/variables/columnsData.js` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 311 | `FrontEnd/src/views/admin/dataTables/variables/tableDataCheck.json` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 312 | `FrontEnd/src/views/admin/dataTables/variables/tableDataComplex.json` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 313 | `FrontEnd/src/views/admin/dataTables/variables/tableDataDevelopment.json` | Trang bảng admin cũ, bảng/modal trước đây hoặc dữ liệu mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây màn hình đang nối. Hai component ngoại lệ đã được gán TV2 | vừa |
| 314 | `FrontEnd/src/views/user/dataTables/index.jsx` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 315 | `FrontEnd/src/views/user/dataTables/components/AppartmentIconButton.js` | Nút thao tác/xóa căn hộ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 316 | `FrontEnd/src/views/user/dataTables/components/AppartmentModal.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 317 | `FrontEnd/src/views/user/dataTables/components/AppartmentTable.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 318 | `FrontEnd/src/views/user/dataTables/components/BillIconButton.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 319 | `FrontEnd/src/views/user/dataTables/components/BillModal.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 320 | `FrontEnd/src/views/user/dataTables/components/BillTable.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 321 | `FrontEnd/src/views/user/dataTables/components/CheckTable.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 322 | `FrontEnd/src/views/user/dataTables/components/ColumnsTable.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 323 | `FrontEnd/src/views/user/dataTables/components/ComplexTable.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 324 | `FrontEnd/src/views/user/dataTables/components/DevelopmentTable.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 325 | `FrontEnd/src/views/user/dataTables/components/IconButton.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 326 | `FrontEnd/src/views/user/dataTables/components/ResidentsTable.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 327 | `FrontEnd/src/views/user/dataTables/components/UserListModal.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 328 | `FrontEnd/src/views/user/dataTables/components/UserModal.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 329 | `FrontEnd/src/views/user/dataTables/variables/columnsData.js` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 330 | `FrontEnd/src/views/user/dataTables/variables/tableDataCheck.json` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 331 | `FrontEnd/src/views/user/dataTables/variables/tableDataComplex.json` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 332 | `FrontEnd/src/views/user/dataTables/variables/tableDataDevelopment.json` | Bảng cư dân cũ, có tham chiếu API quản trị và dataset mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây route | vừa |
| 333 | `FrontEnd/src/views/admin/default/index.jsx` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 334 | `FrontEnd/src/views/admin/default/components/CheckTable.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 335 | `FrontEnd/src/views/admin/default/components/ComplexTable.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 336 | `FrontEnd/src/views/admin/default/components/DailyTraffic.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 337 | `FrontEnd/src/views/admin/default/components/PieCard.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 338 | `FrontEnd/src/views/admin/default/components/Tasks.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 339 | `FrontEnd/src/views/admin/default/components/TotalSpent.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 340 | `FrontEnd/src/views/admin/default/components/UserActivity.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 341 | `FrontEnd/src/views/admin/default/components/WeeklyRevenue.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 342 | `FrontEnd/src/views/admin/default/variables/columnsData.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 343 | `FrontEnd/src/views/admin/default/variables/tableDataCheck.json` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 344 | `FrontEnd/src/views/admin/default/variables/tableDataComplex.json` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 345 | `FrontEnd/src/views/admin/rtl/index.jsx` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 346 | `FrontEnd/src/views/admin/rtl/components/CheckTable.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 347 | `FrontEnd/src/views/admin/rtl/components/ComplexTable.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 348 | `FrontEnd/src/views/admin/rtl/components/DailyTraffic.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 349 | `FrontEnd/src/views/admin/rtl/components/PieCard.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 350 | `FrontEnd/src/views/admin/rtl/components/Tasks.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 351 | `FrontEnd/src/views/admin/rtl/components/TotalSpent.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 352 | `FrontEnd/src/views/admin/rtl/components/UserActivity.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 353 | `FrontEnd/src/views/admin/rtl/components/WeeklyRevenue.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 354 | `FrontEnd/src/views/admin/rtl/variables/columnsData.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 355 | `FrontEnd/src/views/admin/rtl/variables/tableDataCheck.json` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 356 | `FrontEnd/src/views/admin/rtl/variables/tableDataComplex.json` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 357 | `FrontEnd/src/views/user/default/index.jsx` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 358 | `FrontEnd/src/views/user/default/components/CheckTable.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 359 | `FrontEnd/src/views/user/default/components/ComplexTable.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 360 | `FrontEnd/src/views/user/default/components/DailyTraffic.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 361 | `FrontEnd/src/views/user/default/components/PieCard.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 362 | `FrontEnd/src/views/user/default/components/Tasks.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 363 | `FrontEnd/src/views/user/default/components/TotalSpent.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 364 | `FrontEnd/src/views/user/default/components/UserActivity.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 365 | `FrontEnd/src/views/user/default/components/WeeklyRevenue.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 366 | `FrontEnd/src/views/user/default/variables/columnsData.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 367 | `FrontEnd/src/views/user/default/variables/tableDataCheck.json` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 368 | `FrontEnd/src/views/user/default/variables/tableDataComplex.json` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 369 | `FrontEnd/src/views/user/rtl/index.jsx` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 370 | `FrontEnd/src/views/user/rtl/components/CheckTable.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 371 | `FrontEnd/src/views/user/rtl/components/ComplexTable.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 372 | `FrontEnd/src/views/user/rtl/components/DailyTraffic.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 373 | `FrontEnd/src/views/user/rtl/components/PieCard.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 374 | `FrontEnd/src/views/user/rtl/components/Tasks.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 375 | `FrontEnd/src/views/user/rtl/components/TotalSpent.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 376 | `FrontEnd/src/views/user/rtl/components/UserActivity.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 377 | `FrontEnd/src/views/user/rtl/components/WeeklyRevenue.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 378 | `FrontEnd/src/views/user/rtl/variables/columnsData.js` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 379 | `FrontEnd/src/views/user/rtl/variables/tableDataCheck.json` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 380 | `FrontEnd/src/views/user/rtl/variables/tableDataComplex.json` | Dashboard, bảng, task, biểu đồ hoặc dữ liệu tĩnh của template | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Chưa thấy route hoặc thống kê thật | vừa |
| 381 | `FrontEnd/src/views/admin/profile/components/ChangePassModal.js` | Bản hồ sơ trùng, thông báo hoặc thành phần dự án/lưu trữ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 382 | `FrontEnd/src/views/admin/profile/components/Dropzone.js` | Bản hồ sơ trùng, thông báo hoặc thành phần dự án/lưu trữ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 383 | `FrontEnd/src/views/admin/profile/components/General.js` | Bản hồ sơ trùng, thông báo hoặc thành phần dự án/lưu trữ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 384 | `FrontEnd/src/views/admin/profile/components/Notifications.js` | Bản hồ sơ trùng, thông báo hoặc thành phần dự án/lưu trữ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 385 | `FrontEnd/src/views/admin/profile/components/Project.js` | Bản hồ sơ trùng, thông báo hoặc thành phần dự án/lưu trữ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 386 | `FrontEnd/src/views/admin/profile/components/Projects.js` | Bản hồ sơ trùng, thông báo hoặc thành phần dự án/lưu trữ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 387 | `FrontEnd/src/views/admin/profile/components/Storage.js` | Bản hồ sơ trùng, thông báo hoặc thành phần dự án/lưu trữ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 388 | `FrontEnd/src/views/admin/profile/components/Upload.js` | Bản hồ sơ trùng, thông báo hoặc thành phần dự án/lưu trữ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 389 | `FrontEnd/src/views/user/profile/components/Banner.js` | Banner/thông tin trùng, upload hoặc hồ sơ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 390 | `FrontEnd/src/views/user/profile/components/Dropzone.js` | Banner/thông tin trùng, upload hoặc hồ sơ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 391 | `FrontEnd/src/views/user/profile/components/Information.js` | Banner/thông tin trùng, upload hoặc hồ sơ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 392 | `FrontEnd/src/views/user/profile/components/Notifications.js` | Banner/thông tin trùng, upload hoặc hồ sơ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 393 | `FrontEnd/src/views/user/profile/components/Project.js` | Banner/thông tin trùng, upload hoặc hồ sơ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 394 | `FrontEnd/src/views/user/profile/components/Projects.js` | Banner/thông tin trùng, upload hoặc hồ sơ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 395 | `FrontEnd/src/views/user/profile/components/Storage.js` | Banner/thông tin trùng, upload hoặc hồ sơ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 396 | `FrontEnd/src/views/user/profile/components/Upload.js` | Banner/thông tin trùng, upload hoặc hồ sơ mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây hồ sơ hiện tại | vừa |
| 397 | `FrontEnd/src/components/calendar/MiniCalendar.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 398 | `FrontEnd/src/components/card/Mastercard.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 399 | `FrontEnd/src/components/card/Member.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 400 | `FrontEnd/src/components/card/MiniStatistics.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 401 | `FrontEnd/src/components/card/NFT.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 402 | `FrontEnd/src/components/dataDispaly/TimelineRow.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 403 | `FrontEnd/src/components/fields/InputField.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 404 | `FrontEnd/src/components/fields/SwitchField.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 405 | `FrontEnd/src/components/icons/IconBox.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 406 | `FrontEnd/src/components/menu/ItemContent.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 407 | `FrontEnd/src/components/menu/MainMenu.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 408 | `FrontEnd/src/components/menu/TransparentMenu.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 409 | `FrontEnd/src/components/navbar/NavbarAuth.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 410 | `FrontEnd/src/components/navbar/NavbarExample.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 411 | `FrontEnd/src/components/navbar/NavbarLinksAdmin.txt` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 412 | `FrontEnd/src/components/scroll/ScrollToTop.js` | Widget, thẻ, field, menu, navbar hoặc bản sao text template | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Chưa thấy dùng từ màn hình hiện tại | thấp |
| 413 | `FrontEnd/src/variables/charts.js` | Wrapper ApexCharts hoặc cấu hình/dữ liệu biểu đồ mẫu | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Có thể tham khảo khi làm thống kê | vừa |
| 414 | `FrontEnd/src/components/charts/BarChart.js` | Wrapper ApexCharts hoặc cấu hình/dữ liệu biểu đồ mẫu | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Có thể tham khảo khi làm thống kê | vừa |
| 415 | `FrontEnd/src/components/charts/LineAreaChart.js` | Wrapper ApexCharts hoặc cấu hình/dữ liệu biểu đồ mẫu | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Có thể tham khảo khi làm thống kê | vừa |
| 416 | `FrontEnd/src/components/charts/LineChart.js` | Wrapper ApexCharts hoặc cấu hình/dữ liệu biểu đồ mẫu | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Có thể tham khảo khi làm thống kê | vừa |
| 417 | `FrontEnd/src/components/charts/PieChart.js` | Wrapper ApexCharts hoặc cấu hình/dữ liệu biểu đồ mẫu | Mẫu hoặc giao diện cũ | — | TV4, TV5 | LEGACY | Có thể tham khảo khi làm thống kê | vừa |
| 418 | `FrontEnd/src/assets/css/Contact.css` | CSS liên hệ hoặc lịch mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 419 | `FrontEnd/src/assets/css/MiniCalendar.css` | CSS liên hệ hoặc lịch mẫu | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 420 | `FrontEnd/src/assets/img/Announcement.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 421 | `FrontEnd/src/assets/img/AnnouncementWinter.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 422 | `FrontEnd/src/assets/img/map.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 423 | `FrontEnd/src/assets/img/avatars/avatar1.jpg` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 424 | `FrontEnd/src/assets/img/avatars/avatar2.jpg` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 425 | `FrontEnd/src/assets/img/avatars/avatar3.jpg` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 426 | `FrontEnd/src/assets/img/avatars/avatar4.jpg` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 427 | `FrontEnd/src/assets/img/avatars/avatar5.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 428 | `FrontEnd/src/assets/img/avatars/avatar6.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 429 | `FrontEnd/src/assets/img/avatars/avatar7.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 430 | `FrontEnd/src/assets/img/avatars/avatar8.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 431 | `FrontEnd/src/assets/img/avatars/avatar9.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 432 | `FrontEnd/src/assets/img/avatars/avatar10.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 433 | `FrontEnd/src/assets/img/avatars/avatar11.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 434 | `FrontEnd/src/assets/img/dashboards/Debit.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 435 | `FrontEnd/src/assets/img/dashboards/balanceImg.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 436 | `FrontEnd/src/assets/img/dashboards/elipse-light.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 437 | `FrontEnd/src/assets/img/dashboards/fakeGraph.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 438 | `FrontEnd/src/assets/img/dashboards/usa.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 439 | `FrontEnd/src/assets/img/profile/Project1.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 440 | `FrontEnd/src/assets/img/profile/Project2.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 441 | `FrontEnd/src/assets/img/profile/Project3.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 442 | `FrontEnd/src/assets/img/nfts/Nft1.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 443 | `FrontEnd/src/assets/img/nfts/Nft2.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 444 | `FrontEnd/src/assets/img/nfts/Nft3.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 445 | `FrontEnd/src/assets/img/nfts/Nft4.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 446 | `FrontEnd/src/assets/img/nfts/Nft5.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 447 | `FrontEnd/src/assets/img/nfts/Nft6.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 448 | `FrontEnd/src/assets/img/nfts/NftBanner1.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 449 | `FrontEnd/src/assets/img/nfts/apartment_background.webp` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 450 | `FrontEnd/src/assets/img/nfts/bill_background.jpg` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 451 | `FrontEnd/src/assets/img/nfts/home_background.jpg` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 452 | `FrontEnd/src/assets/img/nfts/user_background.webp` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 453 | `FrontEnd/src/assets/img/nfts/user_background_chat.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 454 | `FrontEnd/src/assets/img/nfts/user_background_new.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 455 | `FrontEnd/src/assets/img/nfts/user_background_new2.png` | Ảnh mẫu/nền cũ của dashboard, avatar, hồ sơ hoặc nghiệp vụ | Mẫu hoặc giao diện cũ | — | TV5 | LEGACY | Ngoài cây import đang dùng | thấp |
| 456 | `mysql/docker-compose.yml` | Compose MySQL local hoặc mẫu biến môi trường | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Cấu hình DB riêng. Image chưa pin phiên bản | cao |
| 457 | `mysql/.env.example` | Compose MySQL local hoặc mẫu biến môi trường | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Cấu hình DB riêng. Image chưa pin phiên bản | cao |
| 458 | `.gitignore` | Ignore build, dữ liệu local, file môi trường và hồ sơ local | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Có sửa sẵn. Xem đề xuất trong GIT_WORKFLOW.md | vừa |
| 459 | `README.md` | Giới thiệu, hướng dẫn chạy và quy ước dependency | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Tài liệu hiện hành | cao |
| 460 | `LOCAL_SETUP.md` | Giới thiệu, hướng dẫn chạy và quy ước dependency | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Tài liệu hiện hành | cao |
| 461 | `AGENTS.md` | Quy tắc làm việc chung và điểm vào cho trợ lý AI | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Git nhìn thấy tại lần kiểm tra cuối | cao |
| 462 | `PROJECT_CONTEXT.md` | Quy ước, bối cảnh hoặc nhật ký dự án | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Bản ghi local tại gốc, giữ lại. Bản làm việc chung ở docs/ | cao |
| 463 | `TASK_LOG.md` | Quy ước, bối cảnh hoặc nhật ký dự án | Tích hợp và tài liệu | TV5 | TV1, TV2, TV3, TV4 | SHARED | Bản ghi local tại gốc, giữ lại. Bản làm việc chung ở docs/ | cao |
| 464 | `De tai bai tap lon.docx` | Nguồn yêu cầu hoặc hướng dẫn học phần và minh họa kiểm thử | Tích hợp và tài liệu | TV5 quản lý tham chiếu | TV1, TV2, TV3, TV4 | DEPENDENCY | Đã đọc văn bản, file lưu local và bị ignore | vừa |
| 465 | `Tai lieu bai tap.docx` | Nguồn yêu cầu hoặc hướng dẫn học phần và minh họa kiểm thử | Tích hợp và tài liệu | TV5 quản lý tham chiếu | TV1, TV2, TV3, TV4 | DEPENDENCY | Đã đọc văn bản, file lưu local và bị ignore | vừa |

## Tài nguyên Mazer kiểm kê theo cây

| Đường dẫn thư mục | Số file trong báo cáo | Phân loại | Thành viên xác minh | Vai trò và mức phụ thuộc |
|---|---:|---|---|---|
| `Backend/src/main/resources/static/assets/extensions/` | 6.021 | LEGACY | TV5 | Thư viện bên thứ ba đi kèm template. Thấp với nghiệp vụ BlueMoon |
| `Backend/src/main/resources/static/assets/compiled/` | 95 | LEGACY | TV5 | Bundle và asset đã biên dịch của Mazer. Thấp với nghiệp vụ BlueMoon |
| `Backend/src/main/resources/static/assets/static/` | 93 | LEGACY | TV5 | Font, ảnh và script của template HTML. Thấp với nghiệp vụ BlueMoon |

26 script của nhóm `static/` đã được liệt kê trong báo cáo và nằm trong 93 file trên. Mỗi đường dẫn dưới đây tính từ gốc repository. Các script có trạng thái mẫu Mazer, phân loại `LEGACY`, TV5 xác minh trước khi đổi.

| File | Vai trò |
|---|---|
| `Backend/src/main/resources/static/assets/static/js/initTheme.js` | Khởi tạo theme |
| `Backend/src/main/resources/static/assets/static/js/components/dark.js` | Chuyển theme tối |
| `Backend/src/main/resources/static/assets/static/js/components/sidebar.js` | Điều khiển sidebar |
| `Backend/src/main/resources/static/assets/static/js/helper/isDesktop.js` | Nhận diện kích thước màn hình |
| `Backend/src/main/resources/static/assets/static/js/pages/ckeditor.js` | Ví dụ CKEditor |
| `Backend/src/main/resources/static/assets/static/js/pages/component-toasts.js` | Ví dụ Bootstrap toast |
| `Backend/src/main/resources/static/assets/static/js/pages/dashboard.js` | Biểu đồ dashboard mẫu |
| `Backend/src/main/resources/static/assets/static/js/pages/datatables.js` | Ví dụ DataTables |
| `Backend/src/main/resources/static/assets/static/js/pages/date-picker.js` | Ví dụ chọn ngày |
| `Backend/src/main/resources/static/assets/static/js/pages/filepond.js` | Ví dụ FilePond |
| `Backend/src/main/resources/static/assets/static/js/pages/form-editor.js` | Ví dụ trình soạn thảo |
| `Backend/src/main/resources/static/assets/static/js/pages/form-element-select.js` | Ví dụ ô chọn |
| `Backend/src/main/resources/static/assets/static/js/pages/horizontal-layout.js` | Tương tác layout ngang |
| `Backend/src/main/resources/static/assets/static/js/pages/jquery.js` | Ví dụ tích hợp jQuery |
| `Backend/src/main/resources/static/assets/static/js/pages/jsvectormap.js` | Ví dụ bản đồ vector |
| `Backend/src/main/resources/static/assets/static/js/pages/parsley.js` | Ví dụ validation |
| `Backend/src/main/resources/static/assets/static/js/pages/quill.js` | Ví dụ Quill |
| `Backend/src/main/resources/static/assets/static/js/pages/rater-js.js` | Ví dụ điểm đánh giá |
| `Backend/src/main/resources/static/assets/static/js/pages/simple-datatables.js` | Ví dụ bảng dữ liệu |
| `Backend/src/main/resources/static/assets/static/js/pages/summernote.js` | Ví dụ Summernote |
| `Backend/src/main/resources/static/assets/static/js/pages/sweetalert2.js` | Ví dụ hộp thoại |
| `Backend/src/main/resources/static/assets/static/js/pages/tinymce.js` | Ví dụ TinyMCE |
| `Backend/src/main/resources/static/assets/static/js/pages/toastify.js` | Ví dụ thông báo Toastify |
| `Backend/src/main/resources/static/assets/static/js/pages/ui-apexchart.js` | Ví dụ ApexCharts |
| `Backend/src/main/resources/static/assets/static/js/pages/ui-chartjs.js` | Ví dụ Chart.js |
| `Backend/src/main/resources/static/assets/static/js/pages/ui-todolist.js` | Ví dụ danh sách tác vụ |


## Cách phối hợp trên các file có nhiều consumer

| File hoặc nhóm | Chính | Thành viên liên quan | Nội dung cần thống nhất |
|---|---|---|---|
| `Backend/src/main/java/com/example/demo/security/HomeSecurity.java`, `Backend/src/main/java/com/example/demo/security/JwtAuthenticationFilter.java`, `FrontEnd/src/authguard/AuthGuard.js` | TV1 | TV2–5 | Ma trận quyền, CORS, JWT và session. TV4 phối hợp phần webhook |
| `Backend/src/main/java/com/example/demo/entity/User.java`, `Backend/src/main/java/com/example/demo/service/UserService.java`, `Backend/src/main/java/com/example/demo/controller/AdminListUserController.java` | TV1 | TV2 | ID tài khoản/cư dân, vai trò, payload và đồng bộ vòng đời tài khoản |
| `Backend/src/main/java/com/example/demo/entity/Apartment.java`, `Backend/src/main/java/com/example/demo/entity/Resident.java`, `Backend/src/main/java/com/example/demo/service/ApartmentService.java`, `Backend/src/main/java/com/example/demo/controller/UserApartmentDetailController.java` | TV2 | TV1, TV3, TV4 | ERD, khóa liên kết hai phía, thời điểm sinh phí, quyền và dữ liệu trả về của chi tiết căn hộ |
| `Backend/src/main/java/com/example/demo/entity/Bill.java`, `Backend/src/main/java/com/example/demo/service/BillService.java`, `Backend/src/main/java/com/example/demo/repository/BillRepository.java`, `FrontEnd/src/views/admin/bill/BillTable.js` | TV3 | TV2, TV4, TV5 | Hợp đồng bill, chuyển trạng thái, QR, nhắc hạn, mã đối soát và xóa/liên kết căn hộ |
| `FrontEnd/src/App.js`, `FrontEnd/src/routes.js`, `FrontEnd/src/services/apiConfig.js`, navbar/sidebar và theme trong bảng | TV5 | TV1–4 | Route, quyền hiển thị, base URL, format lỗi và các component dùng chung |
| `Backend/pom.xml`, `Backend/src/main/resources/application.properties`, `Backend/Dockerfile`, `mysql/docker-compose.yml`, `FrontEnd/package.json`, `FrontEnd/package-lock.json` | TV5 | TV1–4 | Dependency, môi trường, build, SMTP, JWT và cấu hình thanh toán. Phối hợp chủ nghiệp vụ khi có thay đổi |

## Tài liệu dùng chung bổ sung trong nhiệm vụ này

Các file dưới đây có quyền `SHARED`. Chúng được tạo sau kiểm kê NHIỆM VỤ 01, vì vậy có bảng riêng để giữ nguyên số liệu đối soát. `AGENTS.md` đã có trong kiểm kê gốc và được cập nhật ngay tại chỗ.

| Đường dẫn | TV chính | Phối hợp | Chức năng |
|---|---|---|---|
| `docs/PROJECT_CONTEXT.md` | TV5 | TV1–4 | Bối cảnh, hiện trạng và các điểm tích hợp |
| `docs/REQUIREMENTS.md` | TV5 | TV1–4 | Yêu cầu và tiêu chí cấp nghiệp vụ |
| `docs/TEAM_ASSIGNMENT.md` | TV5 | TV1–4 | Giữ phạm vi 5 thành viên và quy tắc AI |
| `docs/FILE_OWNERSHIP.md` | TV5 | TV1–4 | Kiểm kê và quyền sửa file |
| `docs/GIT_WORKFLOW.md` | TV5 | TV1–4 | Quy trình nhánh, commit, push, PR và review |
| `docs/TASK_LOG.md` | TV5 | TV1–4 | Tiến độ, quyết định và kiểm thử |
| `docs/API_CONTRACT.md` | TV5 | TV1–4 | API/consumer hiện thấy và contract DRAFT |
| `docs/ERD.md` | TV2 | TV1, TV3–5 | Quan hệ dữ liệu và quyết định DRAFT |
| `docs/TEST_PLAN.md` | TV5 | TV1–4 | Kế hoạch kiểm thử và cách ghi kết quả |

## Tổng kết theo kiểm kê NHIỆM VỤ 01

| Thành viên | Số file Backend chính | Số file Frontend chính | Số file khác chính | Số file SHARED liên quan |
|---|---:|---:|---:|---:|
| TV1 | 26 | 20 | 0 | 124 |
| TV2 | 21 | 16 | 0 | 124 |
| TV3 | 11 | 10 | 0 | 103 |
| TV4 | 0 | 4 | 0 | 91 |
| TV5 | 19 | 60 | 8 | 92 |
| **Tổng** | **77** | **110** | **8** | **139 file duy nhất** |

Quyền chính tính cả OWNER và SHARED có tên người quản lý. Cột SHARED liên quan tính cả file người đó quản lý và file cần họ phối hợp. Kiểm kê gốc có 465 file chi tiết gồm 179 Backend, 276 Frontend, 10 file khác. Theo quyền có 56 OWNER, 139 SHARED, 2 DEPENDENCY, 265 LEGACY, 3 UNASSIGNED. Có thêm 6.209 tài nguyên Mazer tính theo cây như trên. Hai tài liệu học phần, hai bản ghi local, `AGENTS.md` ở thời điểm kiểm kê và `FrontEnd/.env` là sáu đường dẫn local bổ sung ngoài phần Git theo dõi.

Ba file ảnh trong `Backend/image/` là toàn bộ nhóm UNASSIGNED. Phạm vi kiểm kê gốc có 0 file chưa được phân loại. TV4 hiện có ít file chính nhưng có khối lượng triển khai mới đáng kể. TV5 có nhiều file cấu hình và giao diện dùng chung. Phạm vi nghiệp vụ của năm thành viên được giữ theo [phân công](TEAM_ASSIGNMENT.md).
