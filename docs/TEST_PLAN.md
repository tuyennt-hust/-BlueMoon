# Kế hoạch kiểm thử BlueMoon

**Trạng thái:** Kế hoạch dựa trên kiểm tra tĩnh. TV5 điều phối và chủ module xác nhận hành vi kỳ vọng. Chưa chạy build, ứng dụng hoặc test trong nhiệm vụ tài liệu. Kiểm kê NHIỆM VỤ 01 chỉ thấy bài `contextLoads` tại `Backend/src/test/java/com/example/demo/DemoApplicationTests.java`.

## Chuẩn bị

- Dùng Java 17, Maven Wrapper, npm và MySQL local theo [hướng dẫn setup](../LOCAL_SETUP.md). Dùng database thử riêng, dữ liệu giả và email thử được cấp phép.
- Chuẩn bị hai cư dân thuộc hai căn hộ khác nhau, một tài khoản admin đã được cấp cho môi trường test, căn hộ trống, căn hộ có nhiều cư dân, cùng hóa đơn chưa trả/đã trả trên các kỳ.
- Đối soát thanh toán bằng mô phỏng hoặc sandbox được phép sau khi chốt [API contract](API_CONTRACT.md) và [ERD](ERD.md). Không dùng giao dịch thật để kiểm thử ca bên dưới.

## Ca kiểm thử ưu tiên

| Mã | Phụ trách | Ca kiểm thử | Kỳ vọng |
|---|---|---|---|
| T01 | TV1, TV5 | Đăng nhập hợp lệ, sai thông tin, tài khoản vô hiệu, JWT hết hạn, đăng xuất | Đúng vai trò và route. API áp dụng thời hạn/quyền. Phiên trạng thái UI được dọn theo contract đã chốt |
| T02 | TV1, TV2, TV5 | Đăng ký, OTP đúng/sai/hết hạn, gửi lại, quên/đổi mật khẩu và mất session | Tạo đúng vai trò. OTP và phiên được kiểm tra. Dữ liệu cư dân/căn hộ nhất quán |
| T03 | TV1, TV2, TV5 | Admin và cư dân xem/sửa hồ sơ, truy cập API cùng và khác căn hộ | Ma trận quyền và quyền sở hữu dữ liệu đúng contract. Phản hồi giới hạn trường được phép |
| T04 | TV2, TV5 | Thêm/sửa/lọc căn hộ, thao tác cư dân, cập nhật hai phía, nhập số căn hộ trùng | Dữ liệu và liên kết nhất quán. Validation hoạt động. Lịch sử cư trú kiểm tra sau khi có triển khai |
| T05 | TV3, TV2, TV5 | Tạo/sửa/xóa bill, lọc theo căn/hạn/trạng thái, kiểm tra tiền và ngày hạn | Giá trị trả về khớp DB và UI. Xóa/sửa đồng bộ liên kết. Dữ liệu sai được phản hồi theo contract |
| T06 | TV3, TV2, TV5 | Tạo bill cùng khóa nghiệp vụ, tạo lô và thử lại, lỗi giữa chừng | Kỳ vọng chi tiết chờ DRAFT. Kiểm tra tránh bản ghi trùng và nhất quán khi thử lại |
| T07 | TV4, TV3, TV5 | Chọn hóa đơn, mở QR, mô phỏng webhook hợp lệ, lặp, sai số tiền hoặc không khớp hóa đơn | Chỉ dữ liệu đã đối soát tạo giao dịch/cập nhật trạng thái. Sự kiện lặp không ghi hai lần |
| T08 | TV4, TV3, TV5 | Xác nhận tay, kiểm tra lịch sử, tổng hợp theo kỳ | Phân biệt xác nhận tay với kết quả SePay. Chỉ tiêu dashboard khớp dữ liệu hóa đơn/giao dịch được ghi nhận |
| T09 | TV5, TV1–4 | Gửi, đọc thông báo, nhắc đến hạn, kiểm tra các link mở từ navbar | Đúng người nhận và quyền, đúng trạng thái đọc/link đích. Kiểm tra lịch chạy khi có cấu hình phù hợp |
| T10 | TV5, TV1–4 | Khởi động MySQL, backend, frontend và chạy luồng admin lập bill → cư dân xem → thanh toán → admin thống kê | Mỗi bước có bằng chứng riêng. Đánh dấu chặn tại bước thiếu triển khai hoặc cấu hình |

## Ghi nhận kết quả

- **Kiểm kê tĩnh:** Dùng để kiểm tra file/mapping tồn tại và phát hiện mục cần test.
- **Kiểm tra chạy:** Có thể dùng `./mvnw test` hoặc `.\mvnw.cmd test` trong `Backend/` và `npm test -- --watchAll=false`, `npm run build` trong `FrontEnd/` sau khi thiết lập môi trường. Mỗi lệnh có điều kiện riêng. Ca UI và tích hợp cần chạy với dịch vụ phù hợp.
- Mỗi kết quả ghi mã ca, phiên bản/commit, môi trường, dữ liệu giả, lệnh hoặc thao tác, kỳ vọng, kết quả thực tế và trạng thái `PASS`, `FAIL`, `BLOCKED` hoặc `NOT RUN`. Đính kèm bằng chứng đã loại dữ liệu nhạy cảm.
- Các ca phụ thuộc mục DRAFT hoặc chức năng chưa có được ghi `BLOCKED` khi lập đợt kiểm thử. Khi contract đổi, cập nhật ca tương ứng trước khi dùng làm tiêu chí PR.
