# Kế hoạch kiểm thử BlueMoon

**Trạng thái:** Kế hoạch dựa trên kiểm tra tĩnh. TV5 điều phối và chủ module xác nhận hành vi kỳ vọng. Chưa chạy build, ứng dụng hoặc test trong nhiệm vụ tài liệu. Kiểm kê NHIỆM VỤ 01 chỉ thấy bài `contextLoads` tại `Backend/src/test/java/com/example/demo/DemoApplicationTests.java`.

## Chuẩn bị

- Dùng Java 17, Maven Wrapper, npm và MySQL local theo [hướng dẫn setup](../LOCAL_SETUP.md). Dùng database thử riêng, dữ liệu giả và email thử được cấp phép.
- Chuẩn bị hai cư dân thuộc hai căn hộ khác nhau, một tài khoản admin đã được cấp cho môi trường test, căn hộ trống, căn hộ có nhiều cư dân, cùng hóa đơn chưa trả/đã trả trên các kỳ.
- Đối soát thanh toán bằng mô phỏng hoặc sandbox được phép sau khi chốt [API contract](API_CONTRACT.md) và [ERD](ERD.md). Không dùng giao dịch thật để kiểm thử ca bên dưới.

### Chuẩn bị MySQL kiểm thử

1. Từ thư mục gốc repo, kiểm tra service MySQL đang chạy và cổng host được ánh xạ tới `127.0.0.1:3306`. Nếu chưa có container, làm theo [hướng dẫn setup local](../LOCAL_SETUP.md#1-khởi-động-mysql).

   ```powershell
   docker compose -f mysql/docker-compose.yml ps mysql
   docker compose -f mysql/docker-compose.yml port mysql 3306
   Test-NetConnection 127.0.0.1 -Port 3306 -InformationLevel Quiet
   ```

2. Đăng nhập bằng tài khoản quản trị MySQL để chuẩn bị schema test. Nếu dùng root của container, mở phiên bằng `docker compose -f mysql/docker-compose.yml exec mysql mysql -u root -p` và nhập mật khẩu tại prompt. Giữ nguyên các schema phát triển.

   ```sql
   CREATE DATABASE IF NOT EXISTS bluemoon_test CHARACTER SET utf8mb4;
   SELECT User, Host FROM mysql.user WHERE User = 'bluemoon_tester';
   SELECT @@GLOBAL.partial_revokes;
   ```

   Chỉ chạy hai câu dưới đây nếu truy vấn trên chưa có tài khoản `bluemoon_tester`. MySQL sinh mật khẩu riêng và trả về một lần. Lưu mật khẩu vào trình quản lý mật khẩu cá nhân. Nếu tài khoản đã có, giữ thông tin xác thực hiện tại và kiểm tra quyền ở bước 3. Host `%` cho phép kết nối qua mạng Docker. Giữ cổng container được publish trên loopback.

   ```sql
   CREATE USER 'bluemoon_tester'@'%' IDENTIFIED BY RANDOM PASSWORD;
   GRANT ALL PRIVILEGES ON `bluemoon\_test`.* TO 'bluemoon_tester'@'%';
   ```

   Câu `GRANT` trên áp dụng khi `partial_revokes` là `OFF` (`0`), dùng `\_` để dấu gạch dưới khớp theo nghĩa đen. Nếu `partial_revokes` là `ON` (`1`), dùng `` `bluemoon_test`.* `` trong câu `GRANT`. [Tài liệu MySQL 8.4 về GRANT](https://dev.mysql.com/doc/refman/8.4/en/grant.html)

3. Từ máy host, kiểm tra đúng đường kết nối của Backend. Dùng MySQL client hoặc MySQL Workbench với host `127.0.0.1`, cổng `3306`, user `bluemoon_tester` và schema `bluemoon_test`. Với CLI, nhập mật khẩu khi được hỏi.

   ```powershell
   mysql --protocol=TCP -h 127.0.0.1 -P 3306 -u bluemoon_tester -p bluemoon_test
   ```

   ```sql
   SELECT CURRENT_USER(), DATABASE();
   SHOW GRANTS;
   ```

   `CURRENT_USER()` phải là `bluemoon_tester` với host rule MySQL đã khớp, và `DATABASE()` phải là `bluemoon_test`. Quyền thực thi chỉ nằm trên `bluemoon_test.*`. `USAGE ON *.*` không cấp quyền thực thi toàn máy chủ. Nếu thấy quyền trên schema khác, dừng ở bước kiểm tra và nhờ người quản trị rà lại trước khi chạy test. Dùng `bluemoon_tester` cho toàn bộ lượt chạy test.

### Chạy suite Backend với MySQL cô lập

Hai lớp `@SpringBootTest` dùng profile `test`. Trước khi tạo kết nối, cấu hình kiểm tra đủ ba biến `TEST_DB_*`, chỉ nhận URL `jdbc:mysql://127.0.0.1:3306/bluemoon_test` và tài khoản `bluemoon_tester`. Datasource dùng trực tiếp các giá trị đã kiểm tra, từ chối URL Spring/Hikari xung đột và chặn cấu hình kết nối riêng của Hibernate. Hibernate có thể cập nhật schema kiểm thử này.

Trong thư mục `Backend`, chạy `.\mvnw.cmd -version` và xác nhận Maven 3.9.9 cùng Java 17. Nếu Wrapper lỗi trên Windows, áp dụng hướng dẫn bên dưới. Chạy khối lệnh sau từ thư mục gốc repo trong một phiên PowerShell riêng và nhập mật khẩu khi được hỏi. `APP_JWT_SECRET` trong ví dụ là khóa ngẫu nhiên dành cho phiên test. Khối `finally` dọn cả bốn biến môi trường sau khi chạy.

```powershell
Push-Location Backend
try {
    $env:TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon_test'
    $env:TEST_DB_USERNAME = 'bluemoon_tester'
    $testPassword = Read-Host 'Mật khẩu MySQL của bluemoon_tester' -AsSecureString
    $env:TEST_DB_PASSWORD = [pscredential]::new($env:TEST_DB_USERNAME, $testPassword).GetNetworkCredential().Password
    $testJwtBytes = New-Object byte[] 32
    $testJwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $testJwtRandom.GetBytes($testJwtBytes) } finally { $testJwtRandom.Dispose() }
    $env:APP_JWT_SECRET = [Convert]::ToBase64String($testJwtBytes)
    .\mvnw.cmd test
} finally {
    Remove-Item Env:TEST_DB_PASSWORD, Env:TEST_DB_USERNAME, Env:TEST_DB_URL, Env:APP_JWT_SECRET -ErrorAction SilentlyContinue
    if ($testPassword) { $testPassword.Dispose() }
    Pop-Location
}
```

#### Khi Maven Wrapper lỗi trên Windows

Ưu tiên Wrapper nếu hoạt động. Khi `USERPROFILE` chứa dấu cách và Wrapper lỗi khi gọi `mvn.cmd`, tìm Maven 3.9.9 đã tải trong `.m2/wrapper/dists` của người dùng. Chạy đoạn sau trong cùng phiên PowerShell với khối lệnh chạy suite.

```powershell
$testMavenCache = Join-Path $env:USERPROFILE '.m2\wrapper\dists'
$testMaven = Get-ChildItem -LiteralPath $testMavenCache -Recurse -Filter mvn.cmd -File |
    Where-Object { $_.Directory.Parent.Name -eq 'apache-maven-3.9.9' } |
    Select-Object -First 1
if (!$testMaven) { throw 'Không tìm thấy Maven 3.9.9 trong cache Wrapper.' }
& $testMaven.FullName -version
```

Xác nhận Maven 3.9.9 và Java 17 từ kết quả `-version`, rồi thay dòng `.\mvnw.cmd test` trong khối `try` bằng `& $testMaven.FullName test`. Nếu cache chưa có Maven, tải bằng Wrapper trước hoặc dùng bản Maven 3.9.9 được cài trên máy và kiểm tra phiên bản tương tự.

Kết quả runtime được ghi tại [INT-TEST-01C](#int-test-01c--kiểm-chứng-runtime).

## Tiêu chí nghiệm thu GitHub Actions CI

- **Backend CI** dùng Temurin 17 và Maven 3.9.9 trên Ubuntu 24.04. MySQL 8.4.13.1 khởi tạo mới cho mỗi lượt chạy. Health check truy vấn được bằng `bluemoon_tester` trên `bluemoon_test`. Database guard và profile `test` vẫn áp dụng.
- `./mvnw -B -ntp test` phải thành công và log không có lỗi DDL, kết nối JDBC, dữ liệu SQL (SQLState lớp `22` hoặc MySQL `1265/01000`), cú pháp hoặc quyền SQL thuộc bộ lọc. Nội dung phản hồi API lỗi có chủ đích và lỗi ràng buộc lớp `23` không kích hoạt bộ lọc SQLState. Nếu Maven thất bại sau khi Surefire đã xuất XML, job vẫn tải bản report đã lọc lên và giữ kết quả thất bại.
- **Frontend CI** dùng Node.js 24 LTS và npm 10.8.2. Cài đặt từ lockfile, Jest ở chế độ CI và production build đều phải thành công. `CI=false` chỉ áp dụng cho bước build. Suite Jest rỗng hoặc có test lỗi làm job thất bại.
- INT-05C ghi link lượt chạy, SHA, kết quả hai job, tình trạng DDL/SQL và khả năng tải artifact `backend-surefire`. INT-05B **STATIC VERIFIED**. Runtime **NOT RUN**.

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

TV5 đã chuẩn bị schema kiểm thử riêng `bluemoon_test`. TV2 chuẩn bị dữ liệu cư trú giả, TV3 chuẩn bị dữ liệu khoản thu giả, TV5 chuẩn hóa môi trường và nghiệm thu. Chưa tạo fixture hoặc chạy các ca dưới đây trong INT-TEST-01A.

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

### INT-TEST-01C — Kiểm chứng runtime

TV5 chạy bằng PowerShell ngày 08/12/2026 trên `feature/tv5-integration`, baseline `111a7e0` cùng cấu hình INT-TEST-01A. Môi trường dùng Spring profile `test`, schema MySQL `bluemoon_test` và tài khoản `bluemoon_tester` có quyền giới hạn trong schema này.

Maven Wrapper gặp lỗi với đường dẫn Windows chứa dấu cách. TV5 khắc phục bằng cách gọi trực tiếp Maven 3.9.9 trong cache. Lần chạy đầu báo 27 tests, 0 failures và 11 errors do MySQL từ chối xác thực. JDBC kết nối thành công sau khi TV5 xác minh tài khoản và nhập lại mật khẩu.

**Regression chính thức theo log Maven do TV5 cung cấp**

| Test suite | Số ca đạt |
|---|---:|
| `DemoApplicationTests` | 1/1 |
| `HouseholdBillingIntegrationTests` | 10/10 |
| `JwtAuthenticationFilterTest` | 4/4 |
| `HouseholdHeadChangeRequestServiceTest` | 3/3 |
| `HouseholdServiceTest` | 6/6 |
| `UserServiceTest` | 3/3 |
| **Tổng** | **27/27** |

**BUILD SUCCESS**, 0 failures, 0 errors và 0 skipped. Tổng thời gian 29.011 giây. Hoàn tất lúc `2026-12-08T17:44:55+07:00`.

**Fail-fast và recovery theo bằng chứng PR-06-FIX-B/C**

TV5 chạy lại ngày 08/12/2026. TV5 và ChatGPT đã đối chiếu bằng chứng lưu local tại `Backend/target/pr06-evidence/`.

| Mã | Tình huống | Kết quả Maven và nguyên nhân | Trạng thái |
|---|---|---|---|
| ENV-01 | Thiếu `TEST_DB_URL` | `BUILD FAILURE` · `Missing required test environment variable: TEST_DB_URL` | PASS |
| ENV-02 | URL database không hợp lệ | `BUILD FAILURE` · `Tests require local bluemoon_test with the bluemoon_tester account.` | PASS |
| ENV-03 | Tên tài khoản database không hợp lệ | `BUILD FAILURE` với cùng thông báo bảo vệ datasource như ENV-02 | PASS |
| RECOVERY | Khôi phục cấu hình hợp lệ | `BUILD SUCCESS` | PASS |
