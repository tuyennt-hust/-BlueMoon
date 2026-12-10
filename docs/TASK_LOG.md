# Nhật ký công việc BlueMoon

### 2026-12-10 — AUTH-R07/R08/R09, TV1 phối hợp TV5

- Chốt API login: thành công `200` trả JSON `{token}`, sai thông tin `401/AUTH_INVALID_CREDENTIALS`, tài khoản vô hiệu hóa `403/AUTH_ACCOUNT_DISABLED` chỉ sau khi xác minh đúng mật khẩu, lỗi hệ thống `500/AUTH_SYSTEM_ERROR`; role chỉ có `ROLE_ADMIN` và `ROLE_USER`. TV5 còn review contract.
- Backend: `AuthController` không phân biệt tài khoản không tồn tại với mật khẩu sai, không lộ trạng thái tài khoản vô hiệu hóa, trả JWT trong JSON; `GlobalExceptionHandler` dùng mã/message cố định; `JwtAuthenticationFilter` không gán role `ROLE_LEGACY_BILL_ONLY`.
- Frontend: kiểm tra `exp` và role trước khi ghi `localStorage`, xóa token hỏng/hết hạn/sai role; `AuthGuard` chặn `ROLE_USER` vào route admin và không redirect lặp.
- Test: `AuthControllerTest`, `JwtAuthenticationFilterTest` và `GlobalExceptionHandlerTest` PASS với `\.\mvnw.cmd -q '-Dtest=AuthControllerTest,JwtAuthenticationFilterTest,GlobalExceptionHandlerTest' test` (12 tests). Frontend `AuthGuard.test.js` PASS 4/4; `npm.cmd run build` PASS WITH WARNINGS do các warning ESLint có sẵn. `git diff --check` PASS.
- Còn chờ: TV1 rà diff cuối; TV5 review `API_CONTRACT.md`, test tích hợp và xác nhận tương thích các consumer login.

## Trạng thái hiện tại

Giai đoạn hoàn thiện các luồng nghiệp vụ chính. Baseline chạy local ngày 04/12/2026 tại `cc5b9e3` và được ghi trong [báo cáo INT-02B](BASELINE_TEST_REPORT.md). Các ca kiểm thử còn lại được theo dõi theo [kế hoạch kiểm thử](TEST_PLAN.md). [API contract](API_CONTRACT.md) và [ERD](ERD.md) còn DRAFT, chờ các thành viên phụ trách duyệt.

TV2 đã rà mã tĩnh và đề xuất mô hình căn hộ, cư dân, hộ gia đình, lịch sử cư trú và liên kết hóa đơn trong [nhật ký quyết định](members/tv2/DECISIONS.md) và [kế hoạch TV2](members/tv2/PLAN.md). TV2 báo ngày 05/12/2026 rằng TV1, TV3, TV4 và TV5 đã duyệt mô hình. Chưa có xác nhận độc lập của các owner trong [PR #2](https://github.com/tuyennt-hust/-BlueMoon/pull/2) tại thời điểm xử lý. ERD nghiệp vụ vẫn chờ xác nhận chính thức. Schema vật lý, migration và API contract đang DRAFT. Phê duyệt nghiệp vụ của TV5 dưới đây có phạm vi riêng.

## Quyết định ghi nhận tại INT-02C.1

- Cư dân được tự đăng ký. Tài khoản ban quản trị được cấp sẵn.
- Phạm vi V1 và V2 giữ theo đề bài và thống nhất của nhóm. V2 gồm gửi xe và thu hộ điện, nước, internet. Đơn giá ô tô là **1.200.000 VNĐ/xe/tháng**.
- **Triển khai SePay thực tế** là yêu cầu mở rộng đã được nhóm thống nhất. Baseline chỉ ghi nhận mở hộp thoại thanh toán và xác nhận thủ công ở các ca tương ứng.
- Phân công TV1–TV5 và mã BM-01 đến BM-04 được giữ theo hồ sơ hiện hành. API contract và ERD tiếp tục **DRAFT**.

## Quyết định nghiệp vụ PR-02-FIX — APPROVED BY TV5

TV5 phê duyệt BD-01 đến BD-04 ngày 06/12/2026. Các owner liên quan còn cần xác nhận trước khi chốt thiết kế. Kết quả triển khai và kiểm thử được ghi riêng khi có bằng chứng.

| Mã | Nội dung TV5 phê duyệt | Owner cần phối hợp |
|---|---|---|
| BD-01 | Thành viên đang cư trú hợp lệ muốn làm chủ hộ tự gửi yêu cầu. Quyền chỉ đổi khi admin duyệt. Hộ đang hoạt động có người cư trú có đúng một đại diện hợp lệ và lưu lịch sử đại diện. Vai trò chủ hộ tách khỏi quyền quản trị hệ thống. Đặc tả riêng trường hợp chủ hộ rời đi khi còn thành viên và khi thành viên cuối cùng rời hộ. | TV1, TV2, TV5 |
| BD-02 | Ngày bắt đầu/kết thúc cư trú dùng `LocalDate`. Hiệu lực đổi đại diện dùng timestamp để phân biệt nhiều lần đổi trong ngày và tra cứu người đại diện ở thời điểm quá khứ. TV2 đề xuất thiết kế vật lý cho luồng chuyển căn, chuyển hộ và đổi chủ hộ. Kiểu cột DB, timezone, bảng lịch sử và migration còn chờ thiết kế. | TV1–TV5 |
| BD-03 | Đại diện cũ đã rời BlueMoon và còn hóa đơn chưa trả thuộc thời kỳ mình chịu trách nhiệm được đăng nhập giới hạn để xem và thanh toán các hóa đơn đó. Phạm vi quyền chỉ gồm các hóa đơn đủ điều kiện, loại trừ dữ liệu hộ mới, quyền chủ hộ hiện tại và các chức năng cư dân khác. Backend kiểm tra trạng thái dữ liệu hiện hành, kể cả khi JWT còn hiệu lực, và thu hồi quyền giới hạn khi hết nghĩa vụ. | TV1–TV5 |
| BD-04 | Hóa đơn mới lưu hộ chịu trách nhiệm theo kỳ phát sinh, đại diện chịu trách nhiệm theo thời điểm phát hành và số căn hộ hiển thị lúc phát hành. Đổi chủ hộ, chuyển căn hoặc đổi số căn phải giữ đúng lịch sử. Hóa đơn cũ phải đối soát trước khi backfill, chỉ gán khi có đủ căn cứ, ghi riêng trường hợp chưa xác định, giữ `Bill.id` và tham chiếu giao dịch. Quy tắc phát hành muộn cho kỳ trước còn chờ owner xác nhận. | TV2, TV3, TV4, TV1, TV5 |

Đối chiếu BD-01 với các phương án D-28, D-30 và D-62 của TV2. ERD của TV2 hiện mô tả chủ hộ hiện tại gửi yêu cầu. TV1, TV2 và TV5 cần đồng bộ người gửi theo BD-01 và xác nhận cách xử lý hai nhánh dưới đây.

- Chủ hộ rời đi và vẫn còn thành viên cư trú. Giữ hộ hiện tại và lịch sử. Admin duyệt đại diện kế nhiệm trước khi kết thúc lần cư trú của chủ hộ đang rời đi.
- Thành viên cuối cùng rời hộ. Kết thúc hộ vào ngày kết thúc lần cư trú của người đó, giữ lịch sử hộ, hóa đơn và giao dịch.

## Tồn đọng

| Mục | Chủ trì | Phối hợp | Trạng thái |
|---|---|---|---|
| Chốt vai trò cư dân, quyền sở hữu dữ liệu, auth/OTP và cấu hình mail local | TV1 | TV2, TV5 | Đã thử quyền admin/cư dân cơ bản. OTP bị chặn do thiếu thiết lập thử. Chưa thử JWT hết hạn, đổi mật khẩu và quyền liên căn hộ |
| Chốt ERD, liên kết hai phía, hộ gia đình, lịch sử cư trú và liên kết hóa đơn | TV2 | TV1, TV3–5 | TV2 đã rà tĩnh và lập phương án. TV5 đã phê duyệt BD-01 đến BD-04. Owner còn cần xác nhận mô hình nghiệp vụ, sau đó duyệt riêng schema/migration và API theo module |
| Chốt loại phí, kỳ thu, chống trùng và API `/utility-bills`, `/fee-units`, `/bills/batch` | TV3 | TV2, TV4, TV5 | DRAFT. Hai màn hình tiện ích chưa gắn route |
| Hoàn thiện và xác minh SePay đầu cuối, lịch sử và thống kê | TV4 | TV1–3, TV5 | Yêu cầu SePay thực tế đã thống nhất. BM-03 còn mở. Luồng QR/SePay chưa triển khai trong baseline và còn phụ thuộc thiết kế đối soát, cấu hình và môi trường xác minh |
| BM-01 và BM-04 | TV1 | TV5 | Đăng nhập sai trả HTTP 500 khi chạy. Rà mã thấy handler đăng nhập ghi dữ liệu xác thực và phản hồi ra console |
| BM-02 và thao tác trên navbar | TV5 | TV1, TV2 | INT-03-DOC ghi nghiệm thu **PASS WITH LIMITATIONS**. Còn đo chu kỳ polling trên trình duyệt, kiểm tra đổi tài khoản thủ công và xác nhận hoàn tất dọn dữ liệu thử. [Kết quả nghiệm thu](#int-03-doc--nghiệm-thu-notification) |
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
| 2026-12-05 | TV2 — rà mô hình nghiệp vụ ERD và báo cáo phê duyệt | TV2 ghi nhận đã trao đổi với TV1, TV3, TV4 và TV5 về mô hình hộ, cư dân, lịch sử cư trú và nguyên tắc liên kết hóa đơn. TV2 cập nhật `docs/ERD.md` làm cơ sở lập kế hoạch triển khai. Xác nhận độc lập của các owner còn chờ đối chiếu. TV2 chưa xác minh schema MySQL, migration, API contract hoặc runtime, chưa sửa mã nguồn và chưa chạy build/test. |
| 2026-12-06 | PR-02-FIX, xử lý xung đột nhật ký | TV5 xử lý hai vùng trong `docs/TASK_LOG.md` ở worktree riêng và ghi BD-01 đến BD-04 đã được TV5 phê duyệt. Kiểm tra Git gồm trạng thái index, marker, đối chiếu staged diff với `HEAD` và `MERGE_HEAD`, `git diff --check` và `git diff --cached --check`. Chờ TV5 duyệt bản xử lý và owner xác nhận thiết kế. Build và runtime không chạy trong lượt này. |
| 2026-12-07 | PR-03-FINAL-FIX, TV5 | TV5 bổ sung bản sửa trên `5373f60` cho hủy lịch chuyển căn, đối soát hóa đơn chưa có đại diện trước khi ngừng tài khoản và quyền admin tại `mark-paid`. Sửa HouseholdService, UserService, repository, API quản trị và chuỗi bảo mật của các luồng này. Chạy `mvn clean package` với Java 17, Maven 3.9.9 và MySQL thử cô lập. Suite 27/27, gồm 10 ca tích hợp mới. API contract vẫn DRAFT, chờ TV1/TV3 xác nhận bản sửa. Tích hợp thanh toán thực tế tiếp tục thuộc TV4. [PR #3](https://github.com/tuyennt-hust/-BlueMoon/pull/3) |
| 2026-12-08 | INT-SYNC và INT-06A, TV5 | TV5 đồng bộ thủ công từ `add752d` đến `8e0b069`. Preflight xác nhận working tree sạch và `origin/main` (`3bc9942`) là tổ tiên của HEAD. Cập nhật `docs/API_CONTRACT.md` (Household và hợp đồng phí DRAFT), `docs/TEST_PLAN.md` (T06-01 đến T06-07) và nhật ký này. Kiểm tra bằng `git diff --check`, `git diff --stat` và `git status --short`. Chưa tạo schema hoặc kiểm thử runtime. Chờ TV5 nghiệm thu tài liệu và TV2–TV3 chốt các quyết định còn mở. |
| 2026-12-08 | INT-TEST-01A, TV5 | Từ `111a7e0`, thêm `application-test.properties` và `TestDataSourceConfiguration`, áp dụng profile `test` cho `DemoApplicationTests` và `HouseholdBillingIntegrationTests`. Datasource chỉ dùng `bluemoon_test` với tài khoản `bluemoon_tester` đã được TV5 chuẩn bị. Cập nhật hướng dẫn PowerShell trong `docs/TEST_PLAN.md` và ghi kết quả trong nhật ký này. Kiểm tra whitespace và phạm vi diff bằng Git. Cấu hình đã hoàn thành, chưa chạy Maven hoặc kiểm thử hành vi fail-fast và kết nối runtime. |
| 2026-12-08 | INT-TEST-01C, TV5 | Ghi bằng chứng runtime vào `docs/TEST_PLAN.md`. TV5 dùng Maven 3.9.9 trực tiếp từ cache sau khi Wrapper gặp lỗi đường dẫn Windows có dấu cách. Lần đầu có 11 lỗi xác thực MySQL, JDBC kết nối thành công sau khi xác minh tài khoản và nhập lại mật khẩu. Log regression trên profile `test` và schema `bluemoon_test` ghi 27/27, 0 failures, 0 errors, 0 skipped và `BUILD SUCCESS`. TV5 xác nhận ENV-01 đến ENV-03 báo `BUILD FAILURE` và recovery thành công. Tại thời điểm INT-TEST-01C, ba ca fail-fast còn chờ log nguyên nhân. Lượt cập nhật chỉ kiểm tra bằng `git diff --check`, `git diff --stat` và `git status --short`. [Chi tiết kiểm chứng](TEST_PLAN.md#int-test-01c--kiểm-chứng-runtime) |
| 2026-12-08 | PR-06-FIX-B/C, TV5 | TV5 chạy lại ENV-01 đến ENV-03 và RECOVERY. Bằng chứng local tại `Backend/target/pr06-evidence/` đã được TV5 và ChatGPT đối chiếu. Cả bốn ca đạt PASS. Cập nhật `docs/TEST_PLAN.md` với nguyên nhân fail-fast, hướng dẫn chuẩn bị MySQL test và cách gọi Maven từ cache trên Windows. Ghi kết quả trong nhật ký này, giữ regression 27/27. Lượt cập nhật tài liệu chỉ chạy `git diff --check`, `git diff --stat` và `git status --short`. [Chi tiết kiểm chứng](TEST_PLAN.md#int-test-01c--kiểm-chứng-runtime) |
| 2026-12-08 | INT-03B.1, TV5 | Trên `29ae9b4`, bổ sung `NotificationController`, hai DTO, truy vấn theo người nhận trong `NotificationRepository` và transaction trong `NotificationService` cho bốn API inbox. `NotificationIntegrationTests` bao phủ N01–N12 và tài khoản inactive qua Security/JWT hiện hành, dùng profile `test`. Kiểm tra bằng `git status --short`, `git diff --check` và `git diff --stat`. Test **NOT RUN**, chưa xác minh runtime hoặc kết nối navbar. |
| 2026-12-08 | INT-03B.2, TV5 | Trên `cc37c57`, cập nhật `NavbarLinksAdmin.js` và Admin Profile `Notifications.js`, chia sẻ kiểm tra HTTP và quản lý phiên qua `useNotificationInbox.js`. Navbar polling 180 giây, chặn phản hồi cũ sau thao tác ghi và giới hạn điều hướng theo route đã khai báo. Thêm `NotificationInbox.test.js` cho F01–F12. Kiểm tra bằng `git status --short`, `git diff --check` và `git diff --stat`. Test Frontend **NOT RUN**, chờ nghiệm thu đầu cuối. |
| 2026-12-08 | INT-03-DOC, TV5 | Ghi bằng chứng nghiệm thu Notification do TV5 cung cấp và bổ sung đối soát chỉ đọc TV2-S03A vào báo cáo migration. Lượt này chỉ cập nhật tài liệu và kiểm tra diff Git. [Kết quả nghiệm thu](#int-03-doc--nghiệm-thu-notification) · [Đối soát TV2-S03A](DATABASE_MIGRATION_REPORT.md#10-bổ-sung-đối-soát-chỉ-đọc-tv2-s03a) |

### INT-03-DOC — Nghiệm thu Notification

**PASS WITH LIMITATIONS.** Bằng chứng ngày 08/12/2026 do TV5 cung cấp. Phạm vi trình duyệt giới hạn ở các bước được ghi bên dưới.

| Phạm vi | Kết quả và bằng chứng |
|---|---|
| Backend | Commit `cc37c57` (`feat: implement secure notification inbox APIs`). Suite Notification 14/14 PASS và regression Backend 41/41 PASS trên MySQL `bluemoon_test` cô lập. Cả hai lượt có 0 failures, 0 errors, 0 skipped. Các ca cô lập theo người nhận và kiểm soát truy cập đạt |
| Frontend | `NotificationInbox.test.js` 21/21 PASS. Production build **PASS WITH WARNINGS**. Cảnh báo biên dịch có sẵn nằm ngoài phạm vi Notification. Jest ghi cảnh báo future flag của React Router. Dependency giữ nguyên |
| E01–E09 | **PASS** theo quan sát và xác nhận của người thực hiện |
| E10 | **PARTIAL**. Quan sát thấy polling hoạt động. Test tự động bao phủ chu kỳ `180000 ms`. Chưa đo chính xác chu kỳ trên trình duyệt |
| E11 | **BLOCKED** với ca đổi tài khoản thủ công. Test tự động về phiên và cô lập dữ liệu đã đạt. Chưa xác nhận có thể đăng nhập bằng các fixture hiện có, và đăng ký công khai gặp `Authentication failed` |
| E12 | **PASS** trong phạm vi thao tác xóa thông báo đã thử. Người thực hiện quan sát thấy console không có lỗi mới trong thao tác đó |

Tổng nghiệm thu trình duyệt **10 PASS, 1 PARTIAL, 1 BLOCKED**.

**Dọn dữ liệu thử — PENDING CONFIRMATION.** Tạo 5 thông báo tạm cho resident ID `1`. Hai thông báo đã được xóa trong lượt kiểm thử trình duyệt. Ba thông báo còn lại (`39`, `40`, `41`) được xác nhận đã đọc và được xóa trong phạm vi transaction MySQL, với 3 dòng bị ảnh hưởng. Còn chờ người thực hiện xác nhận lệnh `COMMIT` đã hoàn tất và truy vấn kiểm tra trả về 0 bản ghi thử còn lại.

### Phát hiện liên module ngoài phạm vi nghiệm thu Notification

- **BM-01 (TV1).** Đăng nhập sai trả HTTP 500.
- **TV2-F09.** `GET /api/apartments/list` trả HTTP 500.
- **TV1-F05.** `validateForm()` trong quản lý tài khoản gọi `trim()` trên giá trị `undefined`.
- **TV1-F06.** API đăng ký trả lỗi dạng văn bản thuần trong khi Frontend chờ JSON. Phản hồi quan sát được là `Runtime Exception occurred: Authentication failed`. Xác thực SMTP là nguyên nhân nghi ngờ và còn chờ xác minh.
- **Tích hợp route.** Các đích điều hướng thông báo legacy cần được rà lại trong lượt tích hợp sau.

### Finding INT-06A chờ TV2 xác nhận

- `HouseholdService.statusFor` tại `a9a7fb7` có thể ánh xạ `occupancyType = null` của hộ đang cư trú thành `OCCUPIED`. TV2 xác nhận cách xử lý dữ liệu legacy trước khi dùng trạng thái này trong tích hợp phí.
- `docs/members/tv2/DECISIONS.md` còn một mục chờ xác nhận dùng khóa cũ theo `householdId`. TV2 đối chiếu và đồng bộ mục đó với `TRANS-07` và `APT-02`, dùng `apartmentId + period + feeCode`.

### 2026-12-09 — BM-01/BM-04, TV1 phối hợp TV5

TV5 đã đồng ý quy ước log an toàn cho chức năng đăng nhập trên Frontend và Backend: không ghi username, password, request body, token/JWT, Authorization header, raw response hoặc parsed response chứa thông tin xác thực. Đã sửa handler đăng nhập và Axios interceptor để không ghi các dữ liệu này.

Đã thống nhất đăng nhập sai trả HTTP 401 với JSON `code=AUTH_INVALID_CREDENTIALS` và thông báo chung `Invalid username or password`; Frontend hiển thị `Username or password is incorrect.`. Đã sửa `AuthController`, `GlobalExceptionHandler`, `FrontEnd/src/views/auth/signIn/index.jsx` và `FrontEnd/src/services/apiConfig.js`.

Kiểm tra: Frontend production build PASS WITH WARNINGS (warning có sẵn ngoài phạm vi); Backend compile PASS; login đúng HTTP 200 và có JWT; login sai HTTP 401, đúng mã/thông báo, không echo credentials/token. `git diff --check` PASS. Backend test suite chưa chạy hết do thiếu `TEST_DB_URL`, kết quả môi trường: 41 tests, 0 failures, 25 errors khi khởi tạo context.

### 2026-12-10 — TV1-F05/F06 và regression auth

- Sửa `UserModal` để validation không gọi `trim()` trên giá trị thiếu; chuẩn hóa lỗi runtime của đăng ký thành JSON `AUTH_REGISTRATION_FAILED` với thông báo chung, không trả chi tiết exception. Form đăng ký cũng không ghi request/response nhạy cảm ra console.
- Frontend regression: `npm.cmd test -- --watchAll=false` đạt **21/21 PASS**; `npm.cmd run build` đạt **PASS WITH WARNINGS** với cảnh báo có sẵn ngoài phạm vi thay đổi. `git diff --check` đạt PASS.
- Regression runtime login sai và Backend suite chưa chạy được trong môi trường này vì MySQL `127.0.0.1:3306` chưa hoạt động và chưa có cấu hình `TEST_DB_*`; Backend compile chưa hoàn tất do Maven phải tải dependency mới.

## Cách cập nhật

Mỗi mục mới ghi ngày, mã công việc, chủ trì, thay đổi chính, trạng thái, quyết định/điểm chờ, lệnh kiểm tra đã chạy và PR nếu có. Các thay đổi lớn về kiến trúc, dependency hoặc xóa chức năng cần có kế hoạch được đồng ý trước. Khi bối cảnh thay đổi, cập nhật [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md).

| 2026-12-08 | INT-MIGRATION-01A–F, TV5 | Khảo sát read-only MySQL local và đối chiếu JPA/ERD tại `edc458c`. Dev 11 bảng, test 15 bảng/92 cột; 29 cột thiếu ở dev theo chiều so sánh đã chạy. Test có 30 ràng buộc, 28 index; D01–D16 đạt 14 PASS, 2 REVIEW do 5 hóa đơn thiếu ít nhất một snapshot, 0 FAIL theo tiêu chí khảo sát. Ghi 20 finding và đề xuất Expand–Migrate–Validate–Contract; chưa thực thi migration, chưa sửa DB/code, chưa chạy lại Maven. Còn chốt schema, owner và kiểm thử trên bản sao. [Báo cáo khảo sát](DATABASE_MIGRATION_REPORT.md). |

| 2026-12-08 | INT-03B.1-R/T/REG, TV5 | Code review PASS. NotificationIntegrationTests đạt 14/14, 0 failures/errors/skipped, BUILD SUCCESS (49.758s). Regression toàn Backend đạt 41/41, 0 failures/errors/skipped, BUILD SUCCESS (28.639s). Frontend và kiểm thử tích hợp đầu cuối còn chờ nghiệm thu. |

### 2026-12-09 — TV5-COORD-02

Ánh xạ tường minh sáu property SePay trong `application.properties` sau khi đối chiếu `PaymentService` tại `a3e741d`. `SEPAY_API_KEY` dành cho tích hợp API sau này và hiện chưa được service dùng. Cập nhật `LOCAL_SETUP.md` với cách đặt và dọn biến SePay trong PowerShell, phân biệt mock với xác minh thực tế, và thay chỉ dẫn `DB_URL` cho integration test bằng `TEST_DB_*` trên `bluemoon_test` cùng `APP_JWT_SECRET`. Kiểm tra tĩnh bằng `git diff --check`, `git diff --stat`, `git diff --name-only` và rà diff ba file. PR #5 của TV4 chưa merge. Xác minh SePay runtime **NOT RUN**. Không có migration database.

### 2026-12-09 — INT-05A và INT-05B, TV5

- **INT-05A — DESIGN COMPLETE.** Chốt hai job CI độc lập, MySQL test dùng riêng cho Backend và chính sách chạy GitHub Actions.
- **INT-05B — STATIC VERIFIED.** Thêm `.github/workflows/ci.yml` với MySQL test, bộ lọc DDL/SQL, artifact Surefire đã lọc và job Frontend dùng Node.js 24/npm 10.8.2. Cập nhật hướng dẫn trong `LOCAL_SETUP.md` và tiêu chí nghiệm thu trong `docs/TEST_PLAN.md`. Kiểm tra YAML, cú pháp Bash, dữ liệu giả cho bộ lọc log và báo cáo, cùng `git diff --check`. GitHub Actions runtime **NOT RUN**, chờ INT-05C sau khi TV5 duyệt.
- **INT-05B-FIX — STATIC VERIFIED.** Thêm `main` vào trigger `push` (CI-R01) và kiểm tra SQLState lớp `22` cùng MySQL `1265/01000` trong log Hibernate (CI-R03). Kiểm tra YAML, cú pháp Bash, log giả và whitespace. CI-R05 đã được TV5 xác minh PASS. GitHub Actions runtime **NOT RUN**.

### 2026-12-09 — INT-05C / INT-05D, TV5

- **INT-05C — PUSH CI PASS.** [BlueMoon CI run 48255401841](https://github.com/tuyennt-hust/-BlueMoon/actions/runs/48255401841) trên SHA `96a98e7612067dc6f2530999f1b9faa66a059a9c`, hoàn tất 14:51:32 (UTC+7). Backend CI và Frontend CI đều success: MySQL service/health check, Maven test và SQL diagnostics, Jest và production build. Artifact `backend-surefire` đã upload (1.841 bytes, ID `16259799416`, retention 7 ngày). Chưa đọc XML để xác nhận số ca test; negative-path CI và lọc dữ liệu nhạy cảm mới được kiểm tra tĩnh/bằng mẫu, chưa chạy lỗi có chủ đích trên Actions.
- **INT-05D — IN PROGRESS.** Nghiệm thu PR TV5 vào main sau khi hai job trên sự kiện pull_request đạt; kiểm tra lại HEAD/base trước merge, xác minh CI trên main sau merge. Không thay đổi ruleset, không merge nhánh thành viên hoặc PR #5.

### 2026-12-09 — INT-05D, TV5 — ACCEPTED / COMPLETE

- [PR #9](https://github.com/tuyennt-hust/-BlueMoon/pull/9) đã merge bằng merge commit `52ecc1972cf198720549b4404b602687e650efcc` sau khi [CI pull_request 48256062661](https://github.com/tuyennt-hust/-BlueMoon/actions/runs/48256062661) tại `89eb2dd` đạt success cho cả Backend và Frontend.
- [CI main 48256599333](https://github.com/tuyennt-hust/-BlueMoon/actions/runs/48256599333) tại merge commit đạt success (15:00:03 UTC+7); MySQL health check, Maven test/SQL diagnostics, Jest, build và upload artifact đều đạt. [CI TV5 48256725986](https://github.com/tuyennt-hust/-BlueMoon/actions/runs/48256725986) cùng SHA đạt success (15:00:45 UTC+7).
- TV5 xác nhận local main, local TV5 và hai remote đã đồng bộ fast-forward tại `52ecc19`, working tree sạch. Ruleset `28818348` giữ nguyên ACTIVE; PR #5 vẫn OPEN. INT-05A–D hoàn thành; CI là baseline tự động, không thay thế review nghiệp vụ/E2E. Số ca test XML chưa được kiểm độc lập; negative-path CI mới xác minh tĩnh/bằng mẫu. Không thay đổi workflow, nghiệp vụ, database hay ruleset trong lần ghi nhận nghiệm thu này.
