# Product Backlog sơ bộ BlueMoon

TV5 điều phối theo [phân công hiện hành](TEAM_ASSIGNMENT.md). Phạm vi và bằng chứng đến từ [ma trận MH-01–MH-11](REQUIREMENTS_TRACEABILITY.md), [checklist 35 bài](COURSE_CHECKLIST.md) và [baseline INT-02B](BASELINE_TEST_REPORT.md).

**Trạng thái backlog: PROPOSED, chờ nhóm duyệt.** P0 là việc ưu tiên xem xét vì ảnh hưởng bảo mật hoặc bằng chứng chất lượng, P1 là việc chính để hoàn thiện luồng, P2 là việc bổ sung và hoàn thiện hồ sơ. Thứ tự, phụ thuộc và tiêu chí dưới đây là đề xuất. `OPEN` là vấn đề đã ghi nhận, `BLOCKED` là ca hiện thiếu điều kiện thử, `PROPOSED` là hạng mục chưa được duyệt. Với yêu cầu chức năng đã thống nhất, trạng thái thể hiện tiến độ đề xuất hoặc triển khai.

## V1 — Luồng cốt lõi

| ID | Mô tả | Owner | Priority | Dependency | Acceptance criteria | Trạng thái | Yêu cầu liên quan |
|---|---|---|---|---|---|---|---|
| PB-V1-01 | Sửa phản hồi đăng nhập sai, BM-01 | TV1 | P1 | Quy ước lỗi đăng nhập đã duyệt | Sai thông tin trả 4xx theo quy ước được duyệt, UI hiện lỗi phù hợp và đăng nhập hợp lệ tiếp tục vào đúng khu vực. Có kết quả kiểm thử cả hai đường đi. | API ĐÃ DUYỆT · `AuthControllerTest` 11/11. Chưa nghiệm thu UI đầu cuối | MH-01, MH-11, Bài 9.1 |
| PB-V1-02 | Hoàn tất luồng cư dân tự đăng ký, xác minh OTP và quản lý tài khoản | TV1, phối hợp TV2, TV5 | P1 | Môi trường email thử, quy ước session và liên kết cư dân | Cư dân tự đăng ký và xác minh được tài khoản cư dân. Tài khoản ban quản trị được cấp sẵn, tự đăng ký chỉ cấp quyền cư dân. Có bằng chứng OTP đúng/sai/hết hạn, mất phiên, hồ sơ và đổi mật khẩu. | BLOCKED · ca OTP thiếu cấu hình thử | MH-01, MH-02, MH-11 |
| PB-V1-03 | Quản lý căn hộ, hộ gia đình, cư dân và biến động cư trú | TV2, phối hợp TV1 | P1 | PB-QA-04, ERD DRAFT và quy ước quyền dữ liệu | Chủ module duyệt kịch bản vòng đời, liên kết hai phía và lịch sử cư trú. Có ca thêm/sửa/xóa hoặc vô hiệu hóa theo quy tắc đã chốt, tạm trú/tạm vắng và kiểm tra quyền liên căn hộ. | PROPOSED | MH-01, MH-02, Bài 7.4 |
| PB-V1-04 | Hoàn thiện phí định kỳ, đóng góp theo đợt và lập hóa đơn theo hộ | TV3, phối hợp TV2 | P1 | PB-QA-04, khóa hộ/căn và quy tắc kỳ/đợt | Tính phí dịch vụ theo diện tích, áp dụng đơn giá phí dịch vụ và quản lý theo cấu hình đã duyệt. Theo dõi đóng góp tự nguyện theo đợt. Có ca tạo, lọc, sai dữ liệu và thử lại cùng kỳ để kiểm tra trùng. | PROPOSED | MH-03, Bài 6.3–6.5, Bài 9.2 |
| PB-V1-05 | Xác minh ghi nhận thu thủ công theo hộ | TV3, phối hợp TV4 | P1 | PB-V1-04, quy tắc số tiền và chuyển trạng thái được duyệt | Khoản hợp lệ được ghi đúng hộ/hóa đơn, quyền và trạng thái. Kiểm tra số tiền không hợp lệ, khoản nộp lặp và truy vết giao dịch thủ công. | PROPOSED · xác nhận tay đã qua một ca baseline | MH-04, MH-11, Bài 9.3 |
| PB-V1-06 | Hoàn thiện thông báo thu tiền và navbar, BM-02 | TV5, phối hợp TV1, TV2 | P1 | PB-QA-04, quyền người nhận và liên kết hộ/căn hộ | Có bằng chứng thông báo theo hộ/kỳ đến đúng cư dân. Navbar hiển thị thông báo và xử lý đánh dấu đọc/xóa theo API được duyệt. Gửi và xem lịch sử thủ công vẫn qua kiểm thử. | OPEN · ứng viên FINAL-01A đã kiểm thử điều hướng theo `billId` và link cũ có ID. `BL:NOTI-03` chưa triển khai | MH-06, MH-11 |
| PB-V1-07 | Hoàn thiện lịch sử và thống kê thu phí/đóng góp | TV4, phối hợp TV3 và TV5 | P1 | PB-V1-04, PB-V1-05, quy tắc đối soát và chỉ tiêu được duyệt | Lịch sử hiển thị đúng quyền. Tổng tiền, số hộ, khoản đã thu/còn phải thu theo kỳ hoặc đợt khớp hóa đơn và giao dịch. Số liệu phân biệt nguồn ghi nhận thủ công và SePay khi có tích hợp. | OPEN · ứng viên FINAL-01A đã kiểm thử lịch sử và thống kê theo kỳ/đợt với dữ liệu thử. Contract chờ các owner rà | MH-04, MH-05, Bài 6.1, luồng Chương 9 |

**Bằng chứng INT-07 tại `d86263c`.** PB-V1-04 đã kiểm thử cục bộ tính phí ban đầu, chống trùng và form đợt thu. Việc đối soát số tiền của đợt cũ còn chờ quyết định. PB-V1-05 có kiểm thử service cho ghi nhận thanh toán, còn chờ đối chiếu báo cáo. PB-V1-06 có test điều hướng link mới và link cũ, còn chờ kiểm thử gửi đến cư dân đầu cuối.

## V1 — Phần mở rộng SePay của nhóm

### FINAL-03

- AUD-06. Ứng viên khóa đổi mật khẩu theo danh tính đã xác thực trên cả hai route. Hai màn hồ sơ dùng client chung cho `401`, giữ phiên với `403` và hiển thị lỗi nghiệp vụ `400`.
- PB-V1-06. Các API đọc, đánh dấu và xóa thông báo đã có trên baseline FINAL-03. Dòng `BL:NOTI-03` chưa triển khai ở bảng trên thuộc báo cáo lịch sử.
- PB-V1-02 và PB-V1-08. OTP và SePay thực tế chờ môi trường kiểm thử được duyệt. Checkout từ chối tạo QR khi thiếu cấu hình đối soát webhook.

| ID | Mô tả | Owner | Priority | Dependency | Acceptance criteria | Trạng thái | Yêu cầu liên quan |
|---|---|---|---|---|---|---|---|
| PB-V1-08 | Triển khai thanh toán **qua SePay thực tế**, BM-03 | TV4, phối hợp TV3, TV1, TV5 | P1 | PB-QA-04, dữ liệu hóa đơn, quyền truy cập, đối soát và cấu hình nhà cung cấp được duyệt | Cư dân chọn hóa đơn hợp lệ và nhận yêu cầu/QR thanh toán. Hệ thống xác minh webhook từ SePay, đối soát đúng hóa đơn và số tiền, cập nhật một lần và lưu lịch sử. Ca sai số tiền, tham chiếu sai hoặc sự kiện lặp được xử lý theo contract. Bằng chứng ghi rõ môi trường, gồm xác minh tích hợp thực tế trước khi ghi nhận triển khai. | OPEN · yêu cầu triển khai đã thống nhất, baseline chưa có luồng đầu cuối | MH-04, MH-05, MH-08, MH-11 |

## V2 — Gửi xe và thu hộ tiện ích

| ID | Mô tả | Owner | Priority | Dependency | Acceptance criteria | Trạng thái | Yêu cầu liên quan |
|---|---|---|---|---|---|---|---|
| PB-V2-01 | Lập phí gửi xe tháng từ phương tiện đã đăng ký | TV3, phối hợp TV2 | P2 | PB-V1-03, PB-V1-04, mô hình dữ liệu phương tiện | Tính đúng **1.200.000 VNĐ/xe ô tô/tháng** và **70.000 VNĐ/xe máy/tháng** cho phương tiện đủ điều kiện. Có ca nhiều xe, dữ liệu thiếu và chạy lại cùng kỳ. | PROPOSED · phạm vi V2 và giá ô tô đã xác nhận | MH-07 |
| PB-V2-02 | Tích hợp khoản thu hộ điện, nước và internet | TV3, phối hợp TV2, TV5 | P2 | PB-V1-04, PB-QA-04, thông báo nhà cung cấp và quy tắc kỳ thu | Giá trị thu hộ theo hộ/kỳ truy được đến thông báo nguồn. Tạo lô, thử lại, dữ liệu sai và màn hình tra cứu có ca kiểm thử. | PROPOSED | MH-07, MH-11 |

## Đảm bảo chất lượng, tích hợp và hồ sơ học phần

### Theo dõi sau FINAL-01A

| ID | Mức độ | Trạng thái |
|---|---|---|
| AUD-01 · INT-R01 | P0 | ỨNG VIÊN · FINAL-02A-FIX bổ sung đường đọc hóa đơn chưa trả theo snapshot sau chuyển căn. Chờ review bản vá. |
| AUD-02 · Quyền đọc legacy | P0 | ĐÃ NGHIỆM THU ỨNG VIÊN · FINAL-02A. |
| AUD-03 · Bootstrap admin | P0 | ỨNG VIÊN · FINAL-02B bỏ tài khoản seed mặc định và cấp secret theo môi trường. Cần review và đổi thông tin xác thực của tài khoản seed trên các database đã triển khai. |
| AUD-14 · Căn hộ thiếu loại | P1 | ĐÃ NGHIỆM THU ỨNG VIÊN · FINAL-02A. |

| ID | Mô tả | Owner | Priority | Dependency | Acceptance criteria | Trạng thái | Yêu cầu liên quan |
|---|---|---|---|---|---|---|---|
| PB-QA-01 | Xử lý log dữ liệu xác thực, BM-04 | TV1, phối hợp TV5 | P0 | Phạm vi trang đăng nhập và quy ước log | Kiểm tra login đúng/sai và xác nhận log không chứa giá trị thông tin xác thực, token hay phản hồi thô có bí mật. Chức năng đăng nhập giữ đúng hành vi đã chốt. | ĐÃ SỬA · đã rà tĩnh handler đăng nhập; chưa chạy E2E | MH-01, MH-11 |
| PB-QA-02 | Rà dependency bảo mật của frontend, Maven và image Docker | TV5, phối hợp TV1–4 | P0 | Kết quả audit 04/12 và danh mục dependency/image | Có báo cáo theo phiên bản và phạm vi sử dụng, ưu tiên mục critical/high, ghi hướng xử lý và bằng chứng build/smoke test nếu nhóm duyệt áp dụng. | PROPOSED | MH-09, MH-11 |
| PB-QA-03 | Thiết kế và chạy kiểm thử hộp đen/hộp trắng | TV5, phối hợp TV1, TV3, TV4 | P1 | Đặc tả UC/API tương ứng và môi trường thử | Bài 9.1–9.3 có ca theo đầu vào/đầu ra và theo cấu trúc mã. Ghi phương pháp, mã ca, điều kiện, kỳ vọng, kết quả và bằng chứng. Có ca bổ sung cho thống kê theo MH-05. | PROPOSED | MH-01, MH-03–MH-05, MH-11, Bài 9.1–9.3 |
| PB-QA-04 | Điều phối ERD, API contract và tích hợp module | TV5 điều phối API, TV2 chủ trì ERD | P1 | Rà soát của TV1–4 và các module gọi API | Có quyết định được ghi theo chủ module về quyền, quan hệ dữ liệu, kỳ/đợt, chống trùng, chuyển trạng thái và đối soát. Chỉ cập nhật trạng thái từng tài liệu sau khi có phê duyệt được ghi nhận. | PROPOSED · ERD và API DRAFT | MH-01–MH-08, MH-10 |
| PB-QA-05 | Chuẩn hóa môi trường dev và dữ liệu thử | TV5, phối hợp TV1–4 | P2 | Hướng dẫn local, JDK/Maven/Node và MySQL thử | Chạy từ checkout sạch theo hướng dẫn, xác minh Maven Wrapper với cache có dấu cách, ghi cách tạo schema thử và lưu bằng chứng smoke test. | PROPOSED | MH-09, MH-11, Bài 5.1 |
| PB-QA-06 | Đề xuất quản lý chất lượng và CI | TV5, phối hợp TV1–4 | P2 | PB-QA-03, PB-QA-05, quy ước Git | Có phương án kiểm tra build/test cho PR, mẫu báo lỗi, cách lưu kết quả và dữ liệu giả. Nhóm duyệt phạm vi và quy tắc trước khi cấu hình CI. | PROPOSED | MH-09, MH-11, Bài 5.3, Bài 8.2 |
| PB-QA-07 | Hoàn thiện hồ sơ quy trình và Agile | TV5, phối hợp cả nhóm | P2 | Checklist, phân công hiện hành | Xác minh hoặc bổ sung tổng hợp dự án, Charter, kế hoạch, WBS/Gantt, rủi ro, Product/Sprint Backlog, bảng quản lý công việc và bằng chứng cấu hình Git phù hợp. | PROPOSED | MH-09, Bài 2.1–2.4, 3.1–3.3, 4.1–4.3, 5.1–5.3 |
| PB-QA-08 | Hoàn thiện SRS, UML, giao diện và hướng dẫn sử dụng | TV5, phối hợp TV1–4 | P2 | PB-QA-04, ma trận yêu cầu và mã nguồn theo module | Có hồ sơ truy vết SRS đến UC/Activity, mô hình lớp/biểu đồ tương tác, kiến trúc/ERD, mẫu màn hình, điều hướng và đánh giá mẫu thử. Phần còn thiếu có owner và trạng thái. | PROPOSED | MH-10, Bài 2.2, 6.1–6.5, 7.1–7.8, 8.1 |
| PB-QA-09 | Rà coding convention và bài thực hành refactor | TV5 điều phối, TV1–4 phụ trách mã trong module | P2 | Chuẩn mã đã thống nhất và ca hồi quy tương ứng | Có hồ sơ rà chuẩn, ca trước/sau cho thay đổi được duyệt và ghi nhận bài tập Null Object, đa hình, công cụ IDE theo phạm vi thực hành. | PROPOSED | MH-10, MH-11, Bài 8.2–8.6 |
