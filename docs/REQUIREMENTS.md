# Yêu cầu hệ thống BlueMoon

Nguồn là đề bài BlueMoon và phạm vi 5 thành viên của NHIỆM VỤ 01. Mỗi mục ghi năng lực cần đạt. Tình trạng thực hiện xem [bối cảnh](PROJECT_CONTEXT.md) và [nhật ký](TASK_LOG.md).

| Mã | Yêu cầu | Phụ trách | Tiêu chí chấp nhận cấp nghiệp vụ |
|---|---|---|---|
| AUTH-01 | Cư dân tự đăng ký, xác thực email bằng OTP. Tài khoản ban quản lý được cấp sẵn | TV1 | Đăng ký hợp lệ tạo được tài khoản cư dân sau xác minh. Tự đăng ký chỉ cấp quyền cư dân |
| AUTH-02 | Đăng nhập, đăng xuất, JWT và phân quyền ADMIN/RESIDENT | TV1 | Đăng nhập đưa người dùng tới khu vực phù hợp. API quản trị và dữ liệu theo căn hộ áp dụng quyền phía backend |
| AUTH-03 | Quên/đổi mật khẩu, quản lý thông tin cá nhân và tài khoản | TV1 | Có luồng đặt lại qua OTP và đổi mật khẩu. Người dùng chỉ sửa dữ liệu được phép. Admin quản lý tài khoản theo quy tắc đã duyệt |
| RES-01 | Quản lý căn hộ, cư dân, hộ gia đình và thành viên hộ | TV2 | Xem, tìm và cập nhật thông tin theo quyền. Liên kết User–Resident–Apartment thống nhất theo ERD đã duyệt |
| RES-02 | Quản lý thay đổi nhân khẩu, tạm trú và tạm vắng | TV2 | Ban quản lý tra cứu được trạng thái và các thay đổi theo dữ liệu và thời hạn mà nhóm chốt |
| BILL-01 | Quản lý loại khoản thu, đợt thu và khoản đóng góp | TV3 | Phân biệt phí bắt buộc và đóng góp tự nguyện. Xác định được khoản thu áp dụng cho kỳ/đợt, căn hộ/hộ và đơn giá |
| BILL-02 | Lập, tìm/lọc, cập nhật hóa đơn; quản lý hạn, tiền và trạng thái | TV3 | Tạo hóa đơn cho phạm vi đã chọn, lọc theo tiêu chí đã thống nhất. Tạo lại cùng khóa nghiệp vụ tuân thủ quy tắc chống trùng |
| PAY-01 | Tạo giao dịch và QR, xử lý webhook SePay, đối soát và cập nhật hóa đơn | TV4 | Sự kiện hợp lệ được đối chiếu với hóa đơn. Sự kiện lặp không tạo thêm giao dịch hay cập nhật hai lần. Giao dịch chưa được xác minh không tự đổi trạng thái hóa đơn |
| PAY-02 | Lịch sử thanh toán và thống kê thu phí | TV4 | Lịch sử phù hợp quyền truy cập. Số đã thu/còn phải thu theo kỳ đối chiếu được với hóa đơn và giao dịch đã ghi nhận |
| INT-01 | Tích hợp UI/API, cấu hình triển khai và kiểm thử toàn hệ thống | TV5 | Các luồng chính có API contract và ca kiểm thử. Kết quả ghi cách chạy, phạm vi, môi trường và bằng chứng phù hợp |
| DOC-01 | Tài liệu nhóm, SRS, Use Case, Activity, Sequence, Class Diagram, ERD, setup và hướng dẫn sử dụng | TV5, phối hợp TV2 cho ERD | Các tài liệu dùng chung có người phụ trách, trạng thái và đường dẫn trong repo |

## Quy tắc xuyên module

- Giữ stack hiện tại. Dùng vai trò và quyền sở hữu dữ liệu để giới hạn hồ sơ, căn hộ, hóa đơn và lịch sử.
- Dùng dữ liệu giả khi phát triển/kiểm thử. Giữ bí mật và dữ liệu cá nhân ngoài tài liệu, chat AI và Git.
- Thống nhất cách biểu diễn tiền, kỳ thu, ngày hạn, timezone và mã trạng thái giữa frontend, backend và DB.
- Tài liệu yêu cầu nêu đợt đóng góp tự nguyện, phí quản lý/dịch vụ theo kỳ và hướng mở rộng tới điện, nước, internet, gửi xe. Nhóm cần chốt phạm vi từng mốc, đơn giá và nghiệp vụ thu hộ trước khi triển khai.

## Điểm nghiệp vụ chờ thống nhất

- Ai xác nhận liên kết cư dân với căn hộ, cách xác định chủ hộ và thành viên hộ, lưu lịch sử cư trú tới mức nào.
- Vai trò cư dân trong JWT/API, quyền duyệt hoặc cấp tài khoản quản trị, cơ chế cập nhật hồ sơ và kết thúc phiên.
- Quy tắc sinh phí đầu tiên, khóa chống trùng, cách điều chỉnh hoặc hủy hóa đơn và các trạng thái áp dụng.
- Chuyển trạng thái thanh toán, đối soát số tiền, xử lý giao dịch trùng/lệch, xác nhận tay và định nghĩa chỉ tiêu thống kê.

Quyết định chi tiết được ghi trong [API contract DRAFT](API_CONTRACT.md) và [ERD DRAFT](ERD.md) sau khi các thành viên liên quan rà soát.
