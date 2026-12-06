# INT-02B — Báo cáo kiểm thử baseline BlueMoon

- Ngày kiểm thử 04/12/2026, giờ Việt Nam. Điều phối TV5.
- Nhánh `feature/tv5-integration`, commit `cc5b9e325478f0653c41b009ae8753f8c49539ec`. Working tree sạch trước khi chạy.
- Môi trường Windows, Chrome headless 158.0.8127.89, Temurin 17.0.21.1, Maven 3.9.9, Spring Boot 3.4.3, Node 20.18.0, npm 10.8.2, React 18.3.1 và react-scripts 5.0.1.
- React dev server tại `localhost:3000` được dùng lại. Backend được đóng gói lại bằng `mvn -B -ntp -DskipTests package` và chạy JAR bằng Java 17 trên `127.0.0.1:9090`. MySQL image `mysql:8.4.13.1` đang chạy trên `127.0.0.1:3306`. Dùng schema mới `bluemoon_int02b_040b8a7e`. Spring khởi tạo bảng và dữ liệu seed, các ca sau đó dùng tài khoản và dữ liệu giả.
- Cấu hình DB/JWT được nạp vào tiến trình Backend từ file local bị ignore. SMTP được trỏ về loopback trong tiến trình kiểm thử. Không gọi gửi OTP hoặc SePay. Schema thử được giữ lại. Bài `contextLoads` đã qua ở INT-02A.1, INT-02B chạy JAR và kiểm thử HTTP/trình duyệt.

**Quy ước:** PASS khi kết quả quan sát khớp kỳ vọng, FAIL khi chức năng hiện có trả kết quả khác kỳ vọng, BLOCKED khi thiếu điều kiện, NOT TESTED khi ca chưa chạy, NOT IMPLEMENTED khi phần triển khai cần thiết chưa có. Kết quả HTTP và trình duyệt trong bảng là bằng chứng khi chạy. Các nhận định từ mã được ghi riêng.

## Kết quả kiểm thử

| Mã | Chức năng và thao tác | Trạng thái | Kết quả quan sát |
|---|---|---|---|
| ENV-01 | Build lại Backend và khởi động JAR với schema thử | PASS | Maven `BUILD SUCCESS`, Tomcat cổng 9090. Backend đọc dữ liệu seed và ghi được bản ghi thử |
| ENV-02 | Chrome đăng nhập, mở danh sách căn hộ, đối chiếu dữ liệu Backend | PASS | Frontend tại localhost:3000 gọi login HTTP 200, gọi danh sách HTTP 200. API đọc được 50 căn hộ seed từ MySQL |
| AUTH-01 | Mở trang đăng nhập, đăng ký, quan sát form | PASS | Chrome render form đăng nhập và form đăng ký. Form đăng ký có 7 input |
| AUTH-02 | Đăng nhập admin và cư dân thử qua UI | PASS | Login HTTP 200. Admin đến `/admin/data-tables`, cư dân đến `/user/profile`. Token hiện diện trong trình duyệt, giá trị không ghi lại |
| AUTH-03 | Gửi thông tin đăng nhập sai có chủ ý | FAIL | API trả HTTP 500 với lỗi thông tin xác thực. Xem BM-01 |
| AUTH-04 | Gọi API danh sách quản trị trước và sau khi xác thực | PASS | Không đăng nhập HTTP 403, admin đăng nhập HTTP 200, cư dân đăng nhập HTTP 403. Authority quan sát từ JWT là `ROLE_ADMIN` và `ROLE_USER` |
| AUTH-05 | Gửi thông tin đăng ký hợp lệ đến bước giữ session | PASS | `POST /api/auth/register` HTTP 200, có header `Set-Cookie`. Kết quả này chỉ xác nhận bước API trước OTP |
| AUTH-06 | Gửi OTP, xác minh OTP và hoàn tất đăng ký trên trình duyệt | BLOCKED | Thiếu thiết lập OTP thử. Chưa gửi OTP và chưa xác minh cookie qua toàn bộ luồng |
| AUTH-07 | Đăng xuất admin và cư dân bằng menu navbar | PASS | Cả hai về `/auth/sign-in`, token biến mất khỏi localStorage |
| AUTH-08 | JWT hết hạn, đổi mật khẩu và phạm vi dữ liệu liên căn hộ | NOT TESTED | Ca xác thực và phân quyền chi tiết nằm ngoài bằng chứng AUTH-04 |
| APT-01 | Mở màn hình căn hộ admin, tạo một căn hộ giả qua API | PASS | UI nhận danh sách HTTP 200, API tạo HTTP 201 |
| APT-02 | Lọc theo số căn hộ giả, sửa diện tích và đọc lại | PASS | Lọc HTTP 200 trả đúng một hàng. Lưu và đọc lại HTTP 200, diện tích đổi từ 44 sang 45 |
| RES-01 | Thêm tài khoản cư dân giả qua API admin và mở trang cư dân | PASS | Thêm HTTP 200, trang quản trị nhận danh sách HTTP 200, tài khoản mới đăng nhập được |
| RES-02 | Lọc theo tên giả và mở hồ sơ bằng tài khoản cư dân | PASS | Lọc HTTP 200 trả đúng một hàng. `/api/user/home` HTTP 200 |
| RES-03 | Sửa, xóa, kích hoạt hoặc vô hiệu hóa cư dân | NOT TESTED | Trong lượt này dùng thêm, đọc, lọc và đăng nhập |
| BILL-01 | Tạo hóa đơn giả, mở màn hình admin, sửa tiền và đọc lại | PASS | Tạo HTTP 200, danh sách HTTP 200. Lưu và đọc lại HTTP 200, số tiền đổi từ 25.000 sang 26.000 |
| BILL-02 | Lọc API và tìm kiếm trên bảng hóa đơn | PASS | API lọc theo mô tả trả đúng một hàng. Chrome tìm đúng một hàng có mô tả fixture |
| BILL-03 | Xác nhận thủ công hóa đơn giả qua API admin | PASS | HTTP 200. Đọc lại HTTP 200, trạng thái chuyển `UNPAID` → `PAID`. Đây là cập nhật nội bộ, không có giao dịch |
| BILL-04 | Xóa hóa đơn, xuất file, tạo đợt và tạo theo lô | NOT TESTED | Chưa gọi các hành động này. Hiện trạng phần tạo theo lô xem [API contract DRAFT](API_CONTRACT.md) |
| PAY-01 | Mở `/user/payment`, chọn căn hộ của cư dân giả và bấm Pay | PASS | `/api/user/home` và API chi tiết căn hộ trả 200. Hóa đơn fixture xuất hiện, nút Pay mở dialog |
| PAY-02 | Tạo giao dịch, trình bày QR và cập nhật qua SePay | NOT IMPLEMENTED | Khi mở dialog không có lời gọi xử lý thanh toán. `PaymentModal.js` chứa nội dung giữ chỗ và chưa thấy API xử lý được route gọi |
| NOTI-01 | Gửi thông báo nội bộ cho cư dân giả và đọc lịch sử thủ công | PASS | Gửi HTTP 200, lịch sử HTTP 200 chứa đúng thông báo fixture |
| NOTI-02 | Mở navbar để nhận thông báo của người dùng | FAIL | Chrome gọi `GET /api/notifications/check`, phản hồi GET 404. Preflight có thể trả 200. Gọi API trực tiếp bằng token cư dân cũng nhận 404. Xem BM-02 |
| NOTI-03 | Đánh dấu đọc/xóa thông báo trên navbar | NOT IMPLEMENTED | Các URL được navbar tham chiếu nhưng chưa thấy mapping tương ứng. Chưa gọi các thao tác ghi |

Chrome không ghi nhận exception JavaScript chưa được xử lý trong các bước trên. HTTP 404 của navbar vẫn xuất hiện trong Network. Chưa kiểm thử các biến thể bộ lọc, nhiều trình duyệt, retry hay concurrent requests.

## Lỗi và khoảng trống

| Mã | Chức năng và cách tái hiện | Mong đợi | Thực tế và bằng chứng | File liên quan | Ảnh hưởng | Người xử lý |
|---|---|---|---|---|---|---|
| BM-01 | Gửi form đăng nhập với mật khẩu sai cho tài khoản thử, hoặc chạy AUTH-03 | Lỗi xác thực 4xx với phản hồi nhất quán để UI xử lý | HTTP 500. Phản hồi báo lỗi thông tin xác thực | `Backend/src/main/java/com/example/demo/controller/AuthController.java`, `Backend/src/main/java/com/example/demo/exception/GlobalExceptionHandler.java` | Trung bình. Lỗi nghiệp vụ bị xếp thành lỗi máy chủ | TV1, phối hợp TV5 |
| BM-02 | Gửi thông báo nội bộ, sau đó mở màn hình có navbar bằng tài khoản thử | Navbar đọc được thông báo đã lưu của tài khoản | Gửi và lịch sử HTTP 200. GET `/api/notifications/check` trả 404 ở cả Chrome và API | `FrontEnd/src/components/navbar/NavbarLinksAdmin.js`, `Backend/src/main/java/com/example/demo/service/NotificationService.java`, `Backend/src/main/java/com/example/demo/controller/AdminNotificationController.java` | Cao đối với luồng thông báo. Người nhận chưa xem được trên navbar | TV5, phối hợp TV1 và TV2 |
| BM-03 | Đăng nhập cư dân thử, chọn căn hộ có bill chưa trả và bấm Pay | Mở được hướng dẫn hoặc yêu cầu thanh toán hợp lệ khi luồng thanh toán có triển khai | Dialog mở nhưng không có request thanh toán. Kiểm tra mã thấy modal giữ chỗ. PAY-02 là NOT IMPLEMENTED | `FrontEnd/src/views/user/payment/PaymentModal.js`, `FrontEnd/src/views/user/payment/ColumnsTable.js` | Cao đối với thanh toán online. Xem hóa đơn và xác nhận thủ công là các ca riêng đã qua | TV4, phối hợp TV3 |
| BM-04 | Rà handler submit của trang đăng nhập | Console không ghi thông tin xác thực hoặc token | Kiểm tra tĩnh thấy handler log toàn bộ request body, raw response và parsed data. Không thu nội dung các dòng log vào báo cáo | `FrontEnd/src/views/auth/signIn/index.jsx` | Cao khi chia sẻ console, log hoặc debug session | TV1 |

TV2 tiếp tục các ca sửa/xóa cư dân, ràng buộc căn hộ và phân quyền dữ liệu. TV3 tiếp tục xóa hóa đơn, trường hợp biên của bộ lọc và quy tắc tạo theo lô. Lượt này chưa phát hiện lỗi runtime riêng của TV2 hoặc TV3 trong các ca đã chạy.

## Rà soát dependency

`npm.cmd audit --json` chạy ở chế độ báo cáo, trả exit code 1 và có **33 mục** gồm **1 critical, 19 high, 4 moderate, 9 low**. Exit code phản ánh phát hiện của audit. Báo cáo gồm cả gói bị ảnh hưởng gián tiếp, nên 33 mục không tương đương 33 advisory riêng biệt. Trong 33 mục có 3 dependency trực tiếp (`sharp`, `react-scripts`, `react-router-dom`) và 30 gián tiếp. Phân loại build/dev/runtime dưới đây dựa vào đường dùng, vì `react-scripts` khai báo trong `dependencies` nhưng dùng để build, test và chạy dev server.

| Ưu tiên | Trực tiếp / gián tiếp | Khu vực ảnh hưởng | Phát hiện và hướng xử lý |
|---|---|---|---|
| P0 | `react-scripts@5.0.1` trực tiếp. `webpack-dev-server@4.15.2`, `webpack-dev-middleware@5.3.4`, `sockjs`, `websocket-driver@0.7.5` gián tiếp | Dev server/HMR. Báo cáo critical nằm ở `websocket-driver`, high ở CRA và nhánh dev server. Chưa có bằng chứng nhóm gói này chạy trong trình duyệt production | Giữ dev server local và lên việc riêng để kiểm tra bản sửa tương thích của cả chuỗi. Các advisory critical mới hơn trong audit vẫn đánh dấu bản dưới 0.8.2. [Advisory websocket-driver](https://github.com/advisories/GHSA-j7r2-xppq-m353) · [Advisory webpack-dev-server](https://github.com/advisories/GHSA-79cf-xcqc-c78w) |
| P1 | `react-router-dom@6.30.6` trực tiếp (moderate trong audit), `react-router@6.30.6` gián tiếp (high) | Runtime của trình duyệt. App dùng BrowserRouter và điều hướng, chưa xác minh các điều kiện dành riêng cho SSR | Soát các đích điều hướng lấy từ dữ liệu và lập nhánh thử phiên bản đã vá. Audit gợi ý `react-router-dom@7.18.7` là thay đổi major, cần test auth, route, guard và navbar trước khi duyệt. [Advisory router](https://github.com/advisories/GHSA-x8j4-g9rr-8j87) |
| P1 | `sharp@0.33.5` trực tiếp, high | Native Node. Tìm trong `FrontEnd/src` chưa thấy import hoặc sử dụng, nên chưa có bằng chứng ảnh hưởng runtime của trình duyệt | Rà script/build có dùng hay không. Nếu không dùng, đề xuất bỏ ở thay đổi riêng. Nếu cần giữ, đánh giá phiên bản đã vá và tương thích Node trước khi đổi. [Advisory sharp](https://github.com/advisories/GHSA-wq5f-xc86-pv6w) |
| P2 | Gián tiếp. `@svgr/webpack`, `@svgr/plugin-svgo`, `svgo`, `css-select`, `nth-check`, `postcss`, `serialize-javascript`, `workbox-webpack-plugin`, `workbox-build`, `rollup-plugin-terser`, `bfj`, `jsonpath`, `underscore` | Build CSS/SVG, tối ưu và đóng gói. Lockfile còn `postcss@7.0.39` dưới resolve-url-loader, `svgo@1.3.2` và `serialize-javascript@4.0.0/6.0.2` | Ưu tiên kiểm tra bề mặt nhận file hoặc mã nguồn chưa được tin cậy trong build. Dò chuỗi phụ thuộc và thử bản sửa với build sạch. Các mục thấp còn lại chủ yếu nằm trong Jest/jsdom và các gói bên dưới. [Advisory PostCSS](https://github.com/advisories/GHSA-fxqj-rqcc-2cmp) · [Advisory SVGO](https://github.com/advisories/GHSA-w27v-7q3p-w38r) |

Không chạy `npm audit fix`. Đề xuất TV5 xử lý P0 và BM-04 cùng TV1 trước khi chia sẻ môi trường debug, sau đó xử lý BM-01 và BM-02. TV4 phối hợp TV3 chốt luồng thanh toán giả lập. Tách thay đổi dependency khỏi sửa nghiệp vụ, sau đó chạy lại build, smoke test và audit.

## Bằng chứng và giới hạn

- Quan sát từ Maven, log khởi động, phản hồi HTTP và Chrome DevTools. Chỉ ghi mã trạng thái, số lượng bản ghi, route và kết quả kiểm tra. Báo cáo JSON thô của npm được lưu ở `Backend/target/int02b-npm-audit.json`, ngoài Git.
- Không thử khai thác các advisory. Audit chưa bao gồm dependency Maven hoặc image Docker. Không chạy giao dịch, gửi email, dùng dữ liệu thật hoặc thay đổi dependency. Tài liệu này ghi kết quả của commit trên và môi trường local đã nêu.
