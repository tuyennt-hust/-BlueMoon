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
| T06 | TV3, TV2, TV5 | Tạo hóa đơn theo lô, retry, tạo đồng thời và thu theo đợt | Xem tiêu chí nghiệm thu T06 bên dưới |
| T07 | TV4, TV3, TV5 | Chọn hóa đơn, mở QR, mô phỏng webhook hợp lệ, lặp, sai số tiền hoặc không khớp hóa đơn | Chỉ dữ liệu đã đối soát tạo giao dịch/cập nhật trạng thái. Sự kiện lặp không ghi hai lần |
| T08 | TV4, TV3, TV5 | Xác nhận tay, kiểm tra lịch sử, tổng hợp theo kỳ | Phân biệt xác nhận tay với kết quả SePay. Chỉ tiêu dashboard khớp dữ liệu hóa đơn/giao dịch được ghi nhận |
| T09 | TV5, TV1–4 | Gửi, đọc thông báo, nhắc đến hạn, kiểm tra các link mở từ navbar | Đúng người nhận và quyền, đúng trạng thái đọc/link đích. Kiểm tra lịch chạy khi có cấu hình phù hợp |
| T10 | TV5, TV1–4 | Khởi động MySQL, backend, frontend và chạy luồng admin lập bill → cư dân xem → thanh toán → admin thống kê | Mỗi bước có bằng chứng riêng. Đánh dấu chặn tại bước thiếu triển khai hoặc cấu hình |

### Nghiệm thu T06

Đề xuất dùng schema kiểm thử riêng `bluemoon_test` hoặc tái sử dụng schema test hiện có nếu phù hợp. TV2 chuẩn bị dữ liệu cư trú giả, TV3 chuẩn bị dữ liệu khoản thu giả, TV5 chuẩn hóa môi trường và nghiệm thu. Chưa tạo schema hoặc chạy các ca dưới đây.

| Mã | Ca kiểm thử | Kỳ vọng |
|---|---|---|
| T06-01 | Gián đoạn lô 100 hóa đơn sau khi 80 bản ghi đã commit, sau đó retry cùng lô | Chỉ tạo 20 bản ghi còn thiếu. Tổng cộng có 100 hóa đơn |
| T06-02 | Hai admin tạo lô đồng thời với các khóa phí bắt buộc trùng nhau | Mỗi khóa `apartmentId + period + feeCode` có đúng một hóa đơn |
| T06-03 | Retry khi hóa đơn cùng khóa đã tồn tại | Giữ nguyên ID, số tiền, hạn, trạng thái và dữ liệu đã lưu của hóa đơn cũ |
| T06-04 | Hai hộ lần lượt cư trú cùng căn trong cùng kỳ | Không trùng khóa phí bắt buộc. Hộ chịu phí: **PENDING DECISION** (TV2–TV3) |
| T06-05 | Tạo hai đợt đóng góp cùng loại trong một tháng cho cùng một hộ tham gia cả hai | Kết quả được ghi nhận riêng theo từng đợt |
| T06-06 | Một hộ không tham gia đợt đóng góp tự nguyện | Hộ không bị ghi công nợ bắt buộc |
| T06-07 | Chạy lô có bản ghi tạo thành công, bản ghi đã có và bản ghi lỗi | API và UI cùng phân biệt số lượng tạo mới, đã tồn tại và lỗi. Các số khớp kết quả xử lý |

## Ghi nhận kết quả

- **Kiểm kê tĩnh:** Dùng để kiểm tra file/mapping tồn tại và phát hiện mục cần test.
- **Kiểm tra chạy:** Có thể dùng `./mvnw test` hoặc `.\mvnw.cmd test` trong `Backend/` và `npm test -- --watchAll=false`, `npm run build` trong `FrontEnd/` sau khi thiết lập môi trường. Mỗi lệnh có điều kiện riêng. Ca UI và tích hợp cần chạy với dịch vụ phù hợp.
- Mỗi kết quả ghi mã ca, phiên bản/commit, môi trường, dữ liệu giả, lệnh hoặc thao tác, kỳ vọng, kết quả thực tế và trạng thái `PASS`, `FAIL`, `BLOCKED` hoặc `NOT RUN`. Đính kèm bằng chứng đã loại dữ liệu nhạy cảm.
- Các ca phụ thuộc mục DRAFT hoặc chức năng chưa có được ghi `BLOCKED` khi lập đợt kiểm thử. Khi contract đổi, cập nhật ca tương ứng trước khi dùng làm tiêu chí PR.
