# BlueMoon V1.0 — Kiểm tra OTP và SePay

BlueMoon khởi động bằng `.\BlueMoon.ps1 Start`. Mở `http://localhost:3000/auth/sign-in`. Dùng schema nghiệm thu riêng và dừng phiên launcher đang chạy trước khi thay cấu hình. Giữ mật khẩu, khóa và địa chỉ hộp thư kiểm thử trong `Backend/.env.local` bị Git bỏ qua hoặc trong môi trường PowerShell riêng. Biến của tiến trình ưu tiên hơn file local. Kiểm tra sự hiện diện của tên biến, giữ kín giá trị và dùng `Stop` rồi `Start` sau khi thay cấu hình.

## Kết quả bàn giao FINAL-07B

| Mã | Trạng thái | Bằng chứng và giới hạn |
|---|---|---|
| UAT-01 / UAT-02 | PARTIAL theo từng luồng | TV5 xác nhận OTP qua Gmail thật hoạt động. Chưa có bằng chứng riêng cho cả hai luồng Gmail đăng ký và khôi phục. |
| UAT-03 | PARTIAL, TV5 chấp nhận | QR Sandbox tạo được. Webhook Sandbox trả HTTP 401. Đối soát và chống ghi trùng có bằng chứng kiểm thử nội bộ. Chưa xác nhận thanh toán đầu cuối qua Sandbox. Dùng CASH khi demo đối soát. |
| UAT-04 / UAT-05 | PASS | Dùng lại bằng chứng UI từ FINAL-UAT-FIX và CI của PR #26 cho bố cục và bản địa hóa xác thực. |

## UAT-01 / UAT-02 — OTP email

- Backend dùng `smtp.gmail.com:587`, SMTP AUTH và STARTTLS. Bổ sung `MAIL_USERNAME` và `MAIL_PASSWORD` từ tài khoản gửi được phê duyệt. Nếu chính sách tài khoản cho phép, dùng mật khẩu ứng dụng dành riêng cho kiểm thử. [Hướng dẫn mật khẩu ứng dụng của Google](https://support.google.com/accounts/answer/185833)
- Kết nối TCP 587 chỉ xác nhận đường mạng. Cần cả cấu hình xác thực hợp lệ và một hộp thư nhận được phê duyệt. Địa chỉ tổng hợp như `@example.test` không dùng để nghiệm thu giao thư. Giữ nguyên email và mật khẩu của tài khoản showcase hiện có.
- Tại `/auth/sign-up`, dùng tài khoản thử mới và email được phép. Chỉ xác nhận PASS sau khi nhận thư, xác minh thành công tại `/auth/verify` và đăng nhập được. Tại `/auth/forgot-password`, dùng tài khoản thử riêng gắn với hộp thư này. Sau khi nhận thư, xác minh ở `/auth/verify-forgot-password`. Ghi thời gian và kết quả, giữ OTP ngoài ảnh và log bàn giao.
- Giao diện giữ dữ liệu nhập khi gửi thất bại. Phản hồi khôi phục giữ thông báo chung để tránh tiết lộ tài khoản nào tồn tại. Backend vẫn quyết định hạn mức, thời hạn và dùng một lần.

## UAT-03 — SePay

- Checkout cần `SEPAY_BANK_CODE`, `SEPAY_ACCOUNT_NUMBER`, `SEPAY_WEBHOOK_API_KEY` và URL QR hợp lệ (`SEPAY_QR_URL` có mặc định). `SEPAY_BANK_NAME` là tên hiển thị. `SEPAY_API_KEY` không thay khóa xác thực webhook. Thiếu cấu hình checkout trả 409 trước khi tạo giao dịch chờ.
- Dùng tài khoản ngân hàng thử và webhook của SePay Test Mode. Chỉ cung cấp endpoint HTTPS cho `POST /api/webhook/sepay`, với `Authorization: Apikey <khóa thử>`. Giới hạn đường dẫn được chuyển tiếp, giữ giao diện và các API khác trên loopback. [SePay Test Mode](https://docs.sepay.vn/test-mode.html)
- Dùng hóa đơn tổng hợp chưa thanh toán của tài khoản nghiệm thu, tại `/user/payment`. Đối chiếu reference/amount trong QR. Dùng sự kiện giả của Test Mode với đúng reference, số tiền và ID giao dịch. Kiểm tra hóa đơn, bản ghi thanh toán và thống kê, sau đó gửi lại sự kiện để kiểm tra không ghi lặp. Kiểm tra chữ ký sai và số tiền lệch bằng fixture cô lập. Không chuyển tiền.
- Ghi riêng kết quả mô phỏng nội bộ và delivery do SePay Test Mode gửi. Nếu thiếu quyền sử dụng tài khoản thử, khóa hoặc relay HTTPS cho webhook, delivery vẫn BLOCKED.
