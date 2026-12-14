# Ma trận truy vết yêu cầu BlueMoon

## FINAL-07A — Trạng thái nghiệm thu V1.0

| Phạm vi | Bằng chứng phát hành | Giới hạn |
|---|---|---|
| MH-01 / AUTH-01–03 | CI xác thực, kiểm thử quyền và showcase login đã được chấp nhận ở các mốc trước. TV5 xác nhận OTP Gmail thực tế hoạt động. | Ghi nhận xác nhận người dùng. Lượt này không gửi thư và không suy rộng kết quả thành đã nghiệm thu từng luồng đăng ký/khôi phục Gmail. |
| MH-02 / RES-01–02 | Showcase có 16 hộ, 48 thành viên, lịch sử chủ hộ; nghiệm thu API đã xác minh tạm vắng và quyền cư dân. | Dùng bằng chứng FINAL-06C. |
| MH-03–06 / BILL, PAY-02 và thông báo | Demo tạo khoản thu, phát hành hóa đơn, CASH, lịch sử, thống kê và dữ liệu thông báo. SQL/API đã đối soát 15.600.000 phải thu, 2.800.000 đã thu, 12.800.000 còn lại. | Số liệu là dữ liệu tổng hợp. |
| MH-08 / PAY-01 | PARTIAL được TV5 chấp nhận. QR Sandbox tạo được; test nội bộ kiểm tra key, đối soát, quyền và chống trùng. | Webhook Sandbox thật trả 401; probe thấy scheme khớp nhưng key sự kiện không khớp runtime. Không tuyên bố đã thanh toán đầu cuối qua SePay. |
| MH-07 và V2 | Deferred. | Đăng ký phương tiện và thu hộ tiện ích theo nhà cung cấp nằm ngoài mốc V1.0. |
| DOC-01 | Có yêu cầu, ma trận, ERD/API, setup và hướng dẫn demo. | Cần chốt bộ SRS/UML và gói nộp theo yêu cầu học phần; bảng lịch sử bên dưới không xác nhận từng sản phẩm đã hoàn chỉnh. |

## Bằng chứng FINAL-03 trên V1.0

| Yêu cầu | Bằng chứng mục tiêu | Còn cần xác minh |
|---|---|---|
| MH-01 và AUD-06 | Hai route đổi mật khẩu xác định chủ tài khoản từ phiên, giao diện hồ sơ dùng quy ước 400/401/403. `PasswordChangeIntegrationTests`, `PasswordChange.test.jsx`, `AuthControllerTest`. | Phát thư OTP và luồng đăng ký với SMTP được duyệt. |
| MH-02/03/04 | `HouseholdBillingIntegrationTests` trên MySQL test, gồm hộ, hóa đơn và ghi nhận thủ công. Dùng lại bằng chứng quyền FINAL-02. | Nghiệm thu nghiệp vụ và đối soát dữ liệu lịch sử. |
| MH-05 | `PaymentHistory.test.jsx` và `ContributionStatisticsIntegrationTests` kiểm tra lịch sử theo quyền và thống kê theo kỳ/đợt. | Chủ module duyệt contract thống kê. |
| MH-06 | `NotificationIntegrationTests` và `NotificationInbox.test.js` kiểm tra gửi, đọc, đánh dấu/xóa theo quyền và điều hướng. | Luồng trình duyệt đầu cuối. |
| MH-08 | `PaymentIntegrationTests` và `PaymentServiceTest` dùng fixture checkout/webhook, số tiền sai, phát lại và quyền theo snapshot. Thiếu cấu hình webhook làm checkout bị từ chối trước khi tạo giao dịch. | QR và webhook từ môi trường SePay kiểm thử được duyệt. |

TV5 điều phối. Phương hướng và các mã MH-01 đến MH-11 đã được TV5 duyệt từ INT-02C. Bản chi tiết dưới đây chờ nhóm rà soát. Xem [checklist học phần](COURSE_CHECKLIST.md), [Product Backlog sơ bộ](PRODUCT_BACKLOG.md) và [phân công hiện hành](TEAM_ASSIGNMENT.md).

## Phạm vi và quyết định INT-02C.1

| Quyết định đã xác nhận | Áp dụng |
|---|---|
| Cư dân được tự đăng ký. Tài khoản ban quản trị được cấp sẵn | MH-01, V1. OTP email và JWT theo thiết kế hiện có của nhóm. |
| SePay thực tế là yêu cầu triển khai đã được nhóm thống nhất | MH-08, phần mở rộng của nhóm được theo dõi cùng luồng thanh toán V1. Phạm vi gốc của giảng viên và trạng thái triển khai ở baseline được ghi riêng. Bằng chứng sandbox trong tương lai chỉ xác nhận môi trường sandbox. |
| Phí ô tô là **1.200.000 VNĐ/xe/tháng** | MH-07, V2. Phí xe máy trong đề là 70.000 VNĐ/xe/tháng. |
| Giữ phạm vi V1 và V2, mã BM-01 đến BM-04 và phân công hiện hành | V1 gồm các luồng cốt lõi theo đề. V2 bổ sung phí gửi xe và thu hộ điện, nước, internet. |
| ERD và API contract tiếp tục **DRAFT** | Các thiết kế, quy tắc hoặc contract chưa được nhóm thống nhất mang trạng thái **PROPOSED** khi được đề xuất trong backlog. |

## Nguồn và quy ước

- **ĐỀ** là [De tai bai tap lon.docx](../De%20tai%20bai%20tap%20lon.docx), mục **Giới thiệu bài toán** và **Luồng nghiệp vụ cần xử lý**. **BT** là [Tai lieu bai tap.docx](../Tai%20lieu%20bai%20tap.docx), dẫn theo mã bài gốc. Hai tệp nguồn được lưu local.
- **DEC** là các quyết định được TV5 xác nhận trong INT-02C.1 và ghi tại [nhật ký](TASK_LOG.md). **RQ** là mã trong [REQUIREMENTS.md](REQUIREMENTS.md). **BL** là mã ca của [INT-02B](BASELINE_TEST_REPORT.md), chạy ngày 04/12/2026 tại `cc5b9e3`. **TP** là mã kế hoạch trong [TEST_PLAN.md](TEST_PLAN.md). Ví dụ `RQ:PAY-02` là yêu cầu lịch sử và thống kê, còn `BL:PAY-02` là ca QR/SePay. `BM-*` là mã phát hiện.
- Tên Use Case trong bảng là nhãn truy vết. Hồ sơ Use Case còn thiếu được ghi ở cột cuối. `Chưa có mã ca` chỉ ra khoảng trống kiểm thử. `Có một phần` chỉ xác nhận phần có bằng chứng ở cùng hàng.
- Trong cột mã nguồn, `BE` là `Backend/src/main/java/com/example/demo/` và `FE` là `FrontEnd/src/`. Tên file và lớp chỉ vị trí cần đối chiếu. Kết luận runtime lấy từ ca `BL` tương ứng.

## Ma trận MH-01 đến MH-11

| Mã yêu cầu | Nguồn yêu cầu | Phiên bản | Phụ trách | Use Case | Tài liệu thiết kế | Module mã nguồn | Test case | Trạng thái | Bằng chứng | Công việc còn thiếu |
|---|---|---|---|---|---|---|---|---|---|---|
| MH-01 | ĐỀ v1.0 và Luồng 1, BT 9.1, DEC, `RQ:AUTH-01` đến `RQ:AUTH-03` | V1 | TV1, phối hợp TV2 và TV5 | Cư dân tự đăng ký, đăng nhập/đăng xuất, quản trị đăng nhập bằng tài khoản cấp sẵn, quản lý hồ sơ và đổi mật khẩu | [API DRAFT](API_CONTRACT.md), [ERD DRAFT](ERD.md) | BE `AuthController`, `RegisterAuthController`, `HomeSecurity`, `UserController`. FE `views/auth/` | `BL:AUTH-01` đến `BL:AUTH-08`, `TP:T01` đến `TP:T03` | Có một phần | Form, login/logout, phân quyền cơ bản và đăng ký đến bước session đã có quan sát. BM-01 và BM-04 còn mở. | OTP hoàn tất, lỗi xác thực và log, đổi mật khẩu, hết hạn JWT và quyền theo căn hộ |
| MH-02 | ĐỀ v1.0, BT 6.1 và 7.4, `RQ:RES-01`, `RQ:RES-02` | V1 | TV2, phối hợp TV1 | Quản lý căn hộ, cư dân, hộ và thành viên hộ, biến động nhân khẩu, tạm trú/tạm vắng | [ERD DRAFT](ERD.md), [API DRAFT](API_CONTRACT.md) | BE `AdminListApartmentController`, `ResidentController`, `ResidentService`, `AdminListUserController` | `BL:APT-01`, `BL:APT-02`, `BL:RES-01` đến `BL:RES-03`, `TP:T03`, `TP:T04` | Có một phần | Tạo/sửa/lọc căn hộ và thêm/lọc cư dân qua các ca đã chạy. | Vòng đời cư dân, mô hình hộ, liên kết hai chiều, biến động và lịch sử cư trú |
| MH-03 | ĐỀ v1.0 và Luồng 2, BT 6.3–6.5 và 9.2, `RQ:BILL-01`, `RQ:BILL-02` | V1 | TV3, phối hợp TV2 và TV5 | Tạo, tìm và cập nhật khoản thu theo hộ, quản lý phí dịch vụ theo diện tích, phí quản lý hằng tháng và đóng góp tự nguyện theo đợt | [API DRAFT](API_CONTRACT.md), [ERD DRAFT](ERD.md), mẫu UC Tạo khoản thu ở BT 6.4 | BE `AdminBillController`, `BillService`. FE `views/admin/bill/BillTable.js` | `BL:BILL-01`, `BL:BILL-02`, `BL:BILL-04`, `TP:T05`, `TP:T06` | Có một phần | Tạo/sửa và tìm/lọc hóa đơn đơn lẻ đã qua. Dải phí dịch vụ tham khảo và mức phí quản lý BlueMoon được ghi tại mục Nguồn và phạm vi của checklist. | Đặc tả UC theo BlueMoon, kỳ/đợt, đơn giá áp dụng, chống trùng, tạo lô, xóa và xuất |
| MH-04 | ĐỀ v1.0 và Luồng 3, BT 9.3, `RQ:BILL-02`, `RQ:PAY-02` | V1 | TV3, phối hợp TV4 | Ghi nhận khoản nộp theo hộ và xác nhận thanh toán thủ công | [API DRAFT](API_CONTRACT.md), [ERD DRAFT](ERD.md) | BE `AdminBillController`, `BillService` | `BL:BILL-03`, `TP:T08` | Có một phần | Xác nhận tay cập nhật `UNPAID` → `PAID`. | Kiểm thử quyền, số tiền, ghi nhận lặp và liên kết với lịch sử |
| MH-05 | ĐỀ v1.0 và Luồng 4, BT 6.1 và luồng Chương 9, `RQ:PAY-02` | V1 | TV4, phối hợp TV3 | Tra cứu lịch sử và thống kê khoản thu/đóng góp theo kỳ hoặc đợt | [API DRAFT](API_CONTRACT.md), [ERD DRAFT](ERD.md). Đặc tả chỉ tiêu chờ chốt | BE `BillService` là nguồn dữ liệu hóa đơn. Chưa có bằng chứng thống kê đầu cuối | `BL:BILL-02` cho lọc hóa đơn, `TP:T08`, `TP:T10` | Chưa xác minh thống kê | Baseline xác nhận tìm/lọc trên bảng hóa đơn. | Chốt chỉ tiêu, quyền lịch sử và ca đối chiếu số tiền, số hộ, trạng thái |
| MH-06 | ĐỀ phần thông báo thu tiền theo hộ hằng tháng, BT 6.1, API DRAFT và BM-02 cho navbar | V1, gồm phần mở rộng navbar của nhóm | TV5, phối hợp TV1 và TV2 | Gửi thông báo thu phí, cư dân xem thông báo và quản lý trạng thái đọc | [API DRAFT](API_CONTRACT.md), [ERD DRAFT](ERD.md) | BE `AdminNotificationController`, `NotificationService`. FE `NavbarLinksAdmin.js` | `BL:NOTI-01` đến `BL:NOTI-03`, `TP:T09` | Có một phần | Gửi/lịch sử thủ công đã qua. Navbar chạy lỗi 404, BM-02. | Thông báo theo kỳ/hộ, contract người nhận và quyền, đọc/đánh dấu/xóa |
| MH-07 | ĐỀ đoạn v2.0, DEC về đơn giá ô tô, `RQ:BILL-01` | V2 | TV3, phối hợp TV2 và TV5 | Lập phí gửi xe theo phương tiện đăng ký và thu hộ điện, nước, internet theo thông báo nhà cung cấp | [API DRAFT](API_CONTRACT.md), [ERD DRAFT](ERD.md) | Có màn hình tiện ích chưa nối đủ, xem mục hóa đơn tiện ích trong API DRAFT | `BL:BILL-04` chỉ liên quan tạo lô, `TP:T06`. Chưa có mã ca riêng V2 | Chưa xác minh V2 | Rà mã cho thấy hai màn hình tiện ích chưa gắn route. Đơn giá ô tô đã được xác nhận trong DEC. | Thiết kế nguồn phương tiện/chỉ số nhà cung cấp, kỳ thu, API/route và ca tính phí V2 |
| MH-08 | DEC và `RQ:PAY-01`, BT 6.1 minh họa QR | V1, phần mở rộng SePay đã thống nhất | TV4, phối hợp TV3, TV1 và TV5 | Cư dân chọn hóa đơn và thanh toán qua SePay, hệ thống xác minh giao dịch và đối soát | [API DRAFT](API_CONTRACT.md), [ERD DRAFT](ERD.md) | FE `PaymentModal.js`, `ColumnsTable.js`. BE `HomeSecurity` có matcher, baseline chưa xác nhận xử lý đầu cuối | `BL:PAY-01`, `BL:PAY-02`, `TP:T07`, `TP:T10` | Chưa triển khai đầu cuối tại baseline | Hộp thoại mở. Chưa có luồng tạo giao dịch, QR và cập nhật qua SePay. BM-03. | Tích hợp SePay thực tế, cấu hình theo môi trường, xác minh webhook, chống trùng, đối soát và cập nhật hóa đơn |
| MH-09 | BT 2.1–2.4, 3.1–3.3, 4.1–4.3, 5.1–5.3 | V1 và V2, quản trị dự án | TV5 điều phối cùng TV1–4 | Không áp dụng cho nghiệp vụ. Phạm vi là lập kế hoạch và quản lý cấu hình | [Phân công](TEAM_ASSIGNMENT.md), [Git workflow](GIT_WORKFLOW.md), [nhật ký](TASK_LOG.md) | Repo, `AGENTS.md` | Rà hồ sơ theo [checklist](COURSE_CHECKLIST.md) | Có một phần | Có repo, nhánh, tài liệu nhóm và Product Backlog sơ bộ. | Xác minh Sprint Backlog, bảng công việc, Charter, WBS/Gantt, quản lý rủi ro và bằng chứng thao tác Git |
| MH-10 | BT 2.2, 6.1–6.5, 7.1–7.8, 8.1–8.6, `RQ:DOC-01` | V1 và V2, thiết kế và xây dựng | TV5 điều phối tài liệu. TV1–4 phụ trách module, TV2 chủ trì ERD | Use Case tổng quan, Tạo khoản thu và Quản lý thu phí là trọng tâm hướng dẫn | [Yêu cầu](REQUIREMENTS.md), [bối cảnh](PROJECT_CONTEXT.md), [API DRAFT](API_CONTRACT.md), [ERD DRAFT](ERD.md) | BE và FE theo module | Rà thiết kế và mã theo [checklist](COURSE_CHECKLIST.md) | Có một phần | Có yêu cầu, mô tả kiến trúc và mô hình dữ liệu sơ bộ. | Đối chiếu SRS, UML, kiến trúc, giao diện, bài refactor và bằng chứng đánh giá mẫu thử |
| MH-11 | BT 9.1–9.3, `RQ:INT-01`, INT-02A.1 và INT-02B | V1 và V2, đảm bảo chất lượng | TV5 phối hợp TV1–4 | Đăng nhập, tạo khoản thu, thu phí và luồng thống kê đầu cuối | [Test Plan](TEST_PLAN.md), [baseline](BASELINE_TEST_REPORT.md), [hướng dẫn local](../LOCAL_SETUP.md) | BE `AuthController`, `AdminBillController`, `BillService`. Backend có `DemoApplicationTests` | `TP:T01`, `TP:T05`, `TP:T07` đến `TP:T10`. Xem bảng ca `BL` cho phạm vi đã chạy | Có baseline V1 | INT-02B có 24 ca. `contextLoads` qua ở INT-02A.1. | Tách ca hộp đen/hộp trắng, bổ sung kiểm thử nhánh mã, chuẩn hóa môi trường, rà bảo mật và đề xuất CI |
