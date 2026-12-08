# Nhật ký công việc BlueMoon

## Trạng thái hiện tại

Giai đoạn hoàn thiện các luồng nghiệp vụ chính. Baseline chạy local ngày 04/12/2026 tại `cc5b9e3` và được ghi trong [báo cáo INT-02B](BASELINE_TEST_REPORT.md). Các ca kiểm thử còn lại được theo dõi theo [kế hoạch kiểm thử](TEST_PLAN.md). [API contract](API_CONTRACT.md) và [ERD](ERD.md) còn DRAFT, chờ các thành viên phụ trách duyệt.

## Quyết định ghi nhận tại INT-02C.1

- Cư dân được tự đăng ký. Tài khoản ban quản trị được cấp sẵn.
- Phạm vi V1 và V2 giữ theo đề bài và thống nhất của nhóm. V2 gồm gửi xe và thu hộ điện, nước, internet. Đơn giá ô tô là **1.200.000 VNĐ/xe/tháng**.
- **Triển khai SePay thực tế** là yêu cầu mở rộng đã được nhóm thống nhất. Baseline chỉ ghi nhận mở hộp thoại thanh toán và xác nhận thủ công ở các ca tương ứng.
- Phân công TV1–TV5 và mã BM-01 đến BM-04 được giữ theo hồ sơ hiện hành. API contract và ERD tiếp tục **DRAFT**.

## Tồn đọng

| Mục | Chủ trì | Phối hợp | Trạng thái |
|---|---|---|---|
| Chốt vai trò cư dân, quyền sở hữu dữ liệu, auth/OTP và cấu hình mail local | TV1 | TV2, TV5 | Đã thử quyền admin/cư dân cơ bản. OTP bị chặn do thiếu thiết lập thử. Chưa thử JWT hết hạn, đổi mật khẩu và quyền liên căn hộ |
| Chốt ERD, liên kết hai phía, hộ gia đình và lưu lịch sử cư trú | TV2 | TV1, TV3–5 | DRAFT |
| Chốt loại phí, kỳ thu, chống trùng và API `/utility-bills`, `/fee-units`, `/bills/batch` | TV3 | TV2, TV4, TV5 | DRAFT. Hai màn hình tiện ích chưa gắn route |
| Hoàn thiện và xác minh SePay đầu cuối, lịch sử và thống kê | TV4 | TV1–3, TV5 | Yêu cầu SePay thực tế đã thống nhất. BM-03 còn mở. Luồng QR/SePay chưa triển khai trong baseline và còn phụ thuộc thiết kế đối soát, cấu hình và môi trường xác minh |
| BM-01 và BM-04 | TV1 | TV5 | Đăng nhập sai trả HTTP 500 khi chạy. Rà mã thấy handler đăng nhập ghi dữ liệu xác thực và phản hồi ra console |
| BM-02 và thao tác trên navbar | TV5 | TV1, TV2 | Gửi và lịch sử thông báo thủ công đã qua. Đọc trên navbar trả HTTP 404. Đánh dấu đọc/xóa chưa có mapping tương ứng được xác nhận |
| Mở rộng kiểm thử và bằng chứng chất lượng | TV5 | TV1–4 | Còn sửa/xóa/kích hoạt/vô hiệu hóa cư dân, xóa/xuất hóa đơn, tạo đợt/tạo lô, thống kê và thiết kế ca hộp đen/hộp trắng theo Chương 9 |
| Rà hướng dẫn local, dữ liệu demo giả và hướng dẫn sử dụng | TV5 | TV1–4 | Đã xác minh baseline Windows. Còn lỗi Maven Wrapper khi cache chứa dấu cách và cảnh báo ESLint |
| Rà dependency và đề xuất CI | TV5 | TV1–4 | INT-04A/B rà npm, Maven/OSV và gỡ `sharp` không dùng. Audit npm hiện còn 61 mục, gồm một critical ở chuỗi dev server. Còn xác minh image và chốt phương án CRA, Router, Spring Boot. Xem [báo cáo dependency](DEPENDENCY_SECURITY_REPORT.md) |
| Duyệt bộ tài liệu INT-02C.1 trước commit | TV5 | TV1–4 | Phương hướng INT-02C đã được TV5 duyệt. Baseline đã ẩn danh, checklist, ma trận và backlog sơ bộ chờ rà soát tại working tree |

## Lịch sử

| Ngày | Công việc | Kết quả và giới hạn |
|---|---|---|
| 2026-11-30 | Cập nhật `AGENTS.md`, bối cảnh và nhật ký local | Đối chiếu tài liệu với cấu trúc/mã nguồn, ghi hiện trạng, giới hạn và việc còn lại. Chưa chạy ứng dụng hoặc test |
| 2026-12-02 | NHIỆM VỤ 01 | Phân tích tĩnh, đối chiếu route/API và phụ thuộc, kiểm kê 465 file chi tiết và 6.209 tài nguyên Mazer theo cây. Đề xuất quyền phụ trách theo 5 phạm vi đã cho |
| 2026-12-02 | Bộ tài liệu làm việc nhóm | Dùng báo cáo trên để lập 10 Markdown. Kiểm tra Git status và quy tắc ignore. API và ERD ở trạng thái DRAFT. Giữ bản bối cảnh và nhật ký local ở thư mục gốc. Chưa chạy build hoặc test runtime |
| 2026-12-04 | INT-02A.1, chuẩn hóa baseline trên `feature/tv5-integration` | Đã có commit `cc5b9e3`. TV5 bỏ `npm-force-resolutions` và đồng bộ lockfile. `npm.cmd ci`, `npm.cmd ls react-error-overlay` và build Frontend thành công. Chrome headless kiểm tra trang gốc, đăng ký và đăng nhập qua dev server, không ghi nhận `process is not defined` trong lượt kiểm tra. Build Backend với Temurin 17 và Maven 3.9.9 thành công. `contextLoads` qua trên schema MySQL thử riêng (1 test). Compose đã kiểm tra với MySQL 8.4.13.1 và cổng loopback. Còn cảnh báo ESLint và lỗi Wrapper khi đường dẫn cache có dấu cách |
| 2026-12-04 | INT-02B, kiểm thử baseline trên `cc5b9e3` | TV5 chạy Backend và Chrome với schema MySQL thử riêng. 24 ca gồm 16 PASS, 2 FAIL (AUTH-03 và NOTI-02), 1 BLOCKED (AUTH-06), 3 NOT TESTED và 2 NOT IMPLEMENTED. BM-01 và BM-02 có bằng chứng runtime. BM-03 có quan sát mở dialog và đối chiếu mã. BM-04 là phát hiện tĩnh. Audit frontend ghi 33 mục (1 critical, 19 high, 4 moderate, 9 low). Xem [báo cáo baseline](BASELINE_TEST_REPORT.md) |
| 2026-12-05 | INT-02C, rà soát baseline và tính nhất quán | Hoàn thành đối chiếu hai DOCX, xác nhận số ca, mã BM-01 đến BM-04 và tổng audit từ JSON local. TV5 đã duyệt phương hướng đối chiếu 35 bài và ma trận MH-01 đến MH-11. Điểm ẩn danh tên gọi nội bộ được xử lý tại INT-02C.1 |
| 2026-12-05 | INT-02C.1, chốt baseline và thiết lập truy vết | TV5 hoàn thành ẩn danh [baseline](BASELINE_TEST_REPORT.md), giữ nguyên bằng chứng ngày 04/12 tại `cc5b9e3`. Tạo [checklist 35 bài](COURSE_CHECKLIST.md), [ma trận MH-01 đến MH-11](REQUIREMENTS_TRACEABILITY.md) và [Product Backlog sơ bộ](PRODUCT_BACKLOG.md). Đã kiểm tra mã ca, số đếm, phạm vi file và `git diff --check`. Lượt này kiểm tra tài liệu. Hình nhúng trong DOCX chưa được đối chiếu trực quan. Bản chi tiết và các mục PROPOSED chờ duyệt trước commit |
| 2026-12-06 | INT-04A/B, rà và xử lý dependency | TV5 gỡ `sharp` khỏi manifest và lockfile Frontend. `npm audit` đầy đủ và `--omit=dev` cùng giảm 62 xuống 61 mục. Đã chạy `npm ci`, `npm ls`, build, Jest, smoke giao diện đăng nhập và Maven dependency tree với OSV. Build và smoke giao diện qua, Jest không có ca. Xem [báo cáo dependency](DEPENDENCY_SECURITY_REPORT.md) để biết kết quả theo từng phiên bản npm và phần chưa xác minh. Chờ TV5 review |

## Cách cập nhật

Mỗi mục mới ghi ngày, mã công việc, chủ trì, thay đổi chính, trạng thái, quyết định/điểm chờ, lệnh kiểm tra đã chạy và PR nếu có. Các thay đổi lớn về kiến trúc, dependency hoặc xóa chức năng cần có kế hoạch được đồng ý trước. Khi bối cảnh thay đổi, cập nhật [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md).
