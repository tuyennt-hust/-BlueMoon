# Phân công 5 thành viên

Phạm vi dưới đây giữ nguyên theo NHIỆM VỤ 01. Dùng mã TV1–TV5 trong nhánh, PR và nhật ký khi cần xác định vai trò. [FILE_OWNERSHIP.md](FILE_OWNERSHIP.md) ghi file và quyền sửa cụ thể.

| Thành viên | Phạm vi | Điểm phối hợp | Quy tắc khi giao việc cho AI |
|---|---|---|---|
| **TV1 (Vinh)** | Tự đăng ký cư dân, tài khoản ban quản lý cấp sẵn, login/logout, JWT/Spring Security, OTP email, quên/đổi mật khẩu, hồ sơ, quản lý tài khoản và phân quyền ADMIN/RESIDENT. Phụ trách UI/API tương ứng | TV2 về user–resident–apartment. TV3–4 về quyền API nghiệp vụ. TV5 về CORS, cookie, route và contract | Chỉ cấp ngữ cảnh auth và file được giao. Dùng dữ liệu giả cho OTP/session. Mọi thay đổi matcher, claim, role hoặc endpoint dùng chung cần liệt kê consumer và thống nhất trước |
| **TV2 (Vũ)** | Căn hộ, cư dân, hộ gia đình, thành viên hộ, liên kết User–Resident–Apartment, biến động nhân khẩu, tạm trú/tạm vắng. Chủ trì ERD và UI/API tương ứng | TV1 về dữ liệu tài khoản. TV3 về nguồn phát sinh phí. TV4 về dữ liệu hóa đơn theo căn hộ. TV5 về tài liệu ERD và kiểm thử | Dùng sơ đồ DRAFT và dữ liệu giả. Yêu cầu AI nêu chỗ đọc/ghi mỗi phía liên kết. Chờ thống nhất trước khi đổi khóa, cardinality, schema hoặc chuyển dữ liệu |
| **TV3 (Thành)** | Loại khoản thu, đóng góp, đợt thu, lập hóa đơn hộ gia đình, số tiền/hạn/trạng thái, tìm lọc, chống tạo trùng và UI quản trị | TV2 về căn hộ/hộ và lúc sinh bill. TV4 về chuyển trạng thái và thanh toán. TV5 về route, contract và kiểm thử | Đưa cho AI quy tắc tính phí và khóa chống trùng đã chốt. Giữ các nhánh QR/xác nhận tay trong file bill theo thỏa thuận với TV4. Giải thích ảnh hưởng khi sửa hoặc xóa hóa đơn |
| **TV4 (Phúc)** | SePay, tạo giao dịch và QR, tiếp nhận/xác minh webhook, trạng thái giao dịch, cập nhật hóa đơn, chống trùng, lịch sử, thống kê và dashboard. Phụ trách UI/API tương ứng | TV3 quản lý file bill hiện tại. TV1 về quyền. TV2 về dữ liệu căn hộ. TV5 về môi trường và kiểm thử tích hợp | Dùng dữ liệu giao dịch giả và cấu hình sandbox khi đã được phép. Giao AI phân biệt xác nhận tay và xác nhận nhà cung cấp. Các thay đổi vào Bill, Security và cấu hình cần người quản lý chính đồng ý |
| **TV5 (Tuyền)** | API contract, thành phần dùng chung, tích hợp, kiểm thử tích hợp/toàn hệ thống, cấu hình/triển khai, SRS, Use Case, Activity, Sequence, Class Diagram, hướng dẫn, nhật ký. Phối hợp TV2 hoàn thiện ERD | Cả bốn chủ module | Giới hạn tác vụ AI theo giao diện module, file dùng chung đã thống nhất, test hoặc tài liệu. Khi cần sửa nghiệp vụ, thống nhất với chủ file trước và đưa họ vào review. Trách nhiệm tích hợp không cấp quyền sửa toàn repo |

## Giao việc trong VS Code

Mỗi thành viên mở thư mục gốc repo. Kiểm tra nhánh, đọc `AGENTS.md` và tài liệu liên quan, rồi đưa thông tin sau cho trợ lý AI:

```text
Thành viên TV3 | Công việc BILL-02 | Nhánh feat/tv3/bill-filter
Mục tiêu và tiêu chí hoàn thành
Các file được phép sửa theo FILE_OWNERSHIP.md
File SHARED đã thống nhất và thành viên phối hợp
Điểm API/ERD còn DRAFT cần báo lại
Kiểm tra cần chạy và các lệnh Git được phép nếu có
```

Trước khi mở PR, thành viên đọc từng thay đổi do trợ lý tạo, xác nhận file đúng phạm vi, ghi lệnh đã chạy và kết quả. Các quyết định cần thành viên khác duyệt được ghi vào [nhật ký](TASK_LOG.md) hoặc PR liên quan. Chỉ gửi cho AI phần ngữ cảnh cần thiết, bỏ thông tin xác thực và dữ liệu cá nhân.

## Thứ tự phối hợp

1. TV1–2 thống nhất quyền và liên kết tài khoản/cư dân/căn hộ.
2. TV2–3 thống nhất khóa tham chiếu, đơn giá, kỳ thu và thời điểm sinh hóa đơn.
3. TV3–4 thống nhất mã đối soát, giao dịch lặp, trạng thái và dữ liệu thống kê.
4. TV5 chuẩn bị contract và ca kiểm thử song song, tiếp nhận review từ chủ module trước khi tích hợp.
