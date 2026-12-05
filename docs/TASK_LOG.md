# Nhật ký công việc BlueMoon

## Trạng thái hiện tại

Giai đoạn hoàn thiện các luồng nghiệp vụ chính và xác minh khả năng chạy. Kiến trúc React, Spring Boot và MySQL được giữ theo [bối cảnh dự án](PROJECT_CONTEXT.md). Các nhóm auth, căn hộ/cư dân/tài khoản, hóa đơn và thông báo đã có mã. Có hai màn hình tạo hóa đơn tiện ích chưa nối đầy đủ, trang cư dân có khu vực thanh toán và backend đã có một số nhánh xử lý hóa đơn/QR. Trạng thái runtime xem [TEST_PLAN.md](TEST_PLAN.md).

## Tồn đọng

| Mục | Chủ trì | Phối hợp | Trạng thái |
|---|---|---|---|
| Chốt vai trò cư dân, quyền sở hữu dữ liệu, auth/OTP và cấu hình mail local | TV1 | TV2, TV5 | Cần quyết định và kiểm thử |
| Triển khai ERD đã được nhóm duyệt: liên kết hai phía, hộ gia đình và lịch sử cư trú | TV2 | TV1, TV3–5 | Mô hình nghiệp vụ đã duyệt; cần kế hoạch triển khai/migration và cập nhật API theo chủ sở hữu module |
| Chốt loại phí, kỳ thu, chống trùng và API `/utility-bills`, `/fee-units`, `/bills/batch` | TV3 | TV2, TV4, TV5 | DRAFT. Hai màn hình tiện ích chưa gắn route |
| Hoàn thiện và xác minh SePay đầu cuối, lịch sử và thống kê | TV4 | TV1–3, TV5 | Cần contract và triển khai |
| Bổ sung kiểm thử auth, phân quyền, lập bill và thanh toán | TV5 | TV1–4 | Có kế hoạch, chưa chạy trong nhiệm vụ tài liệu |
| Rà hướng dẫn local, dữ liệu demo giả và hướng dẫn sử dụng | TV5 | TV1–4 | Cần xác minh bằng môi trường chạy |
| Duyệt bộ tài liệu và diff `.gitignore`, sau đó mở PR | TV5 | TV1–4 | Git nhìn thấy 10 Markdown tại lần kiểm tra cuối. Chờ duyệt nội dung sẽ đưa lên PR |

## Lịch sử

| Ngày | Công việc | Kết quả và giới hạn |
|---|---|---|
| 2026-11-30 | Cập nhật `AGENTS.md`, bối cảnh và nhật ký local | Đối chiếu tài liệu với cấu trúc/mã nguồn, ghi hiện trạng, giới hạn và việc còn lại. Chưa chạy ứng dụng hoặc test |
| 2026-12-02 | NHIỆM VỤ 01 | Phân tích tĩnh, đối chiếu route/API và phụ thuộc, kiểm kê 465 file chi tiết và 6.209 tài nguyên Mazer theo cây. Đề xuất quyền phụ trách theo 5 phạm vi đã cho |
| 2026-12-02 | Bộ tài liệu làm việc nhóm | Dùng báo cáo trên để lập 10 Markdown. Kiểm tra Git status và quy tắc ignore. API và ERD ở trạng thái DRAFT. Giữ bản bối cảnh và nhật ký local ở thư mục gốc. Chưa chạy build hoặc test runtime |
| 2026-12-04 | INT-02A.1, chuẩn hóa baseline trên `feature/tv5-integration` | TV5 bỏ `npm-force-resolutions` và đồng bộ lockfile. `npm.cmd ci`, `npm.cmd ls react-error-overlay` và build Frontend thành công. Chrome headless kiểm tra trang gốc, đăng ký và đăng nhập qua dev server, không ghi nhận `process is not defined` trong lượt kiểm tra. Build Backend với Temurin 17 và Maven 3.9.9 thành công. `contextLoads` qua trên schema MySQL thử riêng (1 test). Compose đã kiểm tra với MySQL 8.4.13.1 và cổng loopback. Còn cảnh báo ESLint, kết quả npm audit và lỗi Wrapper khi đường dẫn cache có dấu cách. Chờ duyệt trước khi commit |
| 2026-12-05 | TV2 — ghi nhận duyệt mô hình nghiệp vụ ERD | Theo xác nhận của TV2, TV1, TV3, TV4 và TV5 đã duyệt mô hình hộ, cư dân, lịch sử cư trú và nguyên tắc liên kết hóa đơn. Cập nhật `ERD.md` làm tài liệu mô hình đã duyệt để lập kế hoạch triển khai. Chưa xác minh schema MySQL, migration, API contract hoặc runtime; không sửa mã nguồn và không chạy build/test. |

## Cách cập nhật

Mỗi mục mới ghi ngày, mã công việc, chủ trì, thay đổi chính, trạng thái, quyết định/điểm chờ, lệnh kiểm tra đã chạy và PR nếu có. Các thay đổi lớn về kiến trúc, dependency hoặc xóa chức năng cần có kế hoạch được đồng ý trước. Khi bối cảnh thay đổi, cập nhật [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md).
