# Chạy BlueMoon trên máy local

Các file `.env` thật và giá trị môi trường chỉ dùng trên máy cá nhân; không commit chúng. Tạo cấu hình từ các file `.env.example` và thay giá trị mẫu bằng cấu hình riêng.

## Baseline đã kiểm tra trên Windows

| Công cụ | Phiên bản |
| --- | --- |
| JDK | Eclipse Temurin 17.0.21.1. Dùng JDK 17 cho dự án |
| Maven | 3.9.9 qua Maven Wrapper |
| Node.js / npm | Node.js 24 LTS cho quy trình demo hiện tại. Node.js 20.18.0 / npm 10.8.2 là baseline kiểm tra cũ |
| Docker / Compose | 29.10.1 / 5.8.1 |
| MySQL | Image `mysql:8.4.13.1` |

## Khởi động BlueMoon bằng PowerShell

### Chuẩn bị lần đầu

1. Cài JDK 17 và đặt Java 17 đầu `PATH`. Cài Node.js 24 LTS, npm 10.8.2 theo cấu hình CI, và Docker Desktop dùng Linux containers.
2. Nếu chưa có `mysql/.env`, sao chép từ `mysql/.env.example` rồi cấu hình mật khẩu local. Nếu chưa có container MySQL, tạo riêng trong bước chuẩn bị hoặc dùng tùy chọn `-InitializeMySql` bên dưới.
3. Cấu hình `Backend/.env.local` hoặc biến môi trường của phiên PowerShell. Chọn rõ `DB_URL=jdbc:mysql://127.0.0.1:3306/<schema-local>`, rồi đặt `DB_USERNAME`, `DB_PASSWORD` và `APP_JWT_SECRET` theo mục backend bên dưới. Mỗi dòng file có dạng `TÊN=giá_trị`, không có dấu nháy bao ngoài. Biến của phiên PowerShell được ưu tiên. Giữ nguyên các file môi trường đã có.
4. Chuẩn bị schema local tương thích với phiên bản JAR, đã có tài khoản `ADMIN` đang hoạt động và ít nhất một căn hộ. Launcher kiểm tra hai điều kiện này bằng `SELECT` để tránh initializer ghi dữ liệu khi khởi động.
5. Tại thư mục gốc repo, chuẩn bị JAR và các gói frontend một lần. Đóng gói lại sau khi cập nhật backend và cài lại gói frontend khi lockfile thay đổi.

```powershell
Push-Location Backend
.\mvnw.cmd -B -ntp -DskipTests package
Pop-Location
Push-Location FrontEnd
npm.cmd ci --legacy-peer-deps --no-audit --no-fund
Pop-Location
```

### Khởi động hằng ngày và demo

```powershell
.\BlueMoon.ps1           # Khởi động MySQL hiện có nếu cần, rồi mở dịch vụ
.\BlueMoon.ps1 Check     # Kiểm tra chỉ đọc, cần MySQL đang chạy
.\BlueMoon.ps1 Status    # Kiểm tra tiến trình thuộc launcher và HTTP readiness
.\BlueMoon.ps1 Stop      # Dừng backend và frontend do launcher mở
.\BlueMoon.ps1 Restart   # Kiểm tra cấu hình và MySQL, rồi khởi động lại phiên của launcher
```

Launcher dùng JAR mặc định `Backend/target/demo-0.0.1-SNAPSHOT.jar` và mở frontend bằng dev server hiện tại. Sau khi cả hai sẵn sàng, mở [Frontend](http://localhost:3000). Backend nghe tại [localhost:9090](http://localhost:9090). Lệnh lặp lại nhận diện phiên đang chạy. `Stop` giữ MySQL chạy và bỏ qua các dịch vụ do người dùng mở riêng.

`Start` và `Restart` in thời gian kiểm tra MySQL, chờ backend và chờ frontend. Launcher dùng lại JAR và `node_modules` đã chuẩn bị, đồng thời kiểm tra thời điểm sửa file đầu vào so với artifact mặc định. Đóng gói lại sau mỗi thay đổi mã hoặc cấu hình backend được đóng gói. Chạy lại `npm ci` khi manifest hoặc lockfile frontend thay đổi. Khi đổi nhánh hoặc khôi phục artifact, dùng JAR được xây từ đúng commit vì thời điểm sửa file không xác minh được nguồn gốc artifact. Dùng `Restart` để áp dụng JAR hay cấu hình mới cho phiên đang chạy.

Trước buổi demo, mở Docker Desktop, chuẩn bị sẵn schema và tài khoản demo, rồi chạy `Check`. Có thể chọn JAR đã được nhóm kiểm tra bằng `.\BlueMoon.ps1 Start -BackendJar 'D:\duong-dan\bluemoon-demo.jar'`. Lặp lại với cùng JAR và schema sẽ dùng lại phiên sẵn sàng. Dùng `Restart` khi đổi JAR hoặc cấu hình. Để cho phép Compose tạo container còn thiếu, chạy `.\BlueMoon.ps1 Start -InitializeMySql`. Compose có thể tạo database mặc định trên volume mới. Một database trống vẫn cần được chuẩn bị riêng trước khi launcher mở backend. Khi máy khởi động chậm, dùng ví dụ `-TimeoutSeconds 120`.

Backend dùng Hibernate `validate`, tắt SQL initialization và scheduler. Launcher kiểm tra HTTP qua `127.0.0.1`. Vẫn mở frontend bằng `http://localhost:3000` để khớp cấu hình CORS. Các tiến trình chạy nền. Launcher in đường dẫn JAR và thư mục log riêng trong `%TEMP%` của tài khoản Windows hiện tại. Nếu Java hoặc Node thoát trước khi sẵn sàng, launcher báo mã thoát, dòng lỗi liên quan khi nhận diện được và đường dẫn stdout/stderr. Giữ log trên máy và rà nội dung trước khi chia sẻ.

Khi xác minh với schema test/demo đã được phê duyệt, đặt `DB_URL` của phiên PowerShell và thêm `-ExpectedSchema` để launcher từ chối cấu hình trỏ sang schema khác.

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon_test'
.\BlueMoon.ps1 Start -ExpectedSchema bluemoon_test
```

### Lỗi thường gặp

| Lỗi | Cách xử lý |
| --- | --- |
| PowerShell chặn script | Nếu chính sách máy cho phép và đã kiểm tra nội dung script, chạy `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\BlueMoon.ps1`. Dùng cùng cách và thêm `Check` hoặc `Stop` khi cần. Tùy chọn chỉ áp dụng cho tiến trình con. |
| Docker Engine chưa sẵn sàng hoặc sai context | Mở Docker Desktop, chọn local Linux engine. Kiểm tra container MySQL của Compose publish `127.0.0.1:3306`. |
| MySQL báo thiếu quyền hoặc thiếu dữ liệu khởi tạo | Kiểm tra schema đã chọn, thông tin kết nối, quyền đọc `users` và `apartments`, tài khoản `ADMIN` đang hoạt động và dữ liệu căn hộ. |
| Cổng 9090 hoặc 3000 đang bận | Dùng `Stop` cho phiên do launcher mở, hoặc dừng tiến trình ngoài launcher từ terminal đã mở nó. |
| Thiếu JAR, thiếu gói frontend hoặc dịch vụ thoát | Mở stdout/stderr từ đường dẫn launcher báo. Đóng gói lại JAR từ commit đang dùng nếu artifact cũ. Kiểm tra schema tương ứng với JAR nếu thấy `Schema-validation`. Khi chẩn đoán thủ công, giữ `ddl-auto=validate`, `spring.sql.init.mode=never` và scheduler tắt. |

## 1. Khởi động MySQL

Trong PowerShell:

```powershell
cd mysql
if (-not (Test-Path -LiteralPath .env)) {
    Copy-Item .env.example .env
}
```

Mở `mysql/.env`, đặt `MYSQL_ROOT_PASSWORD` thành mật khẩu local của bạn, rồi chạy:

```powershell
docker compose config --quiet
docker compose up -d --no-recreate mysql
docker compose ps mysql
```

Compose mở MySQL tại `127.0.0.1:3306`, tạo `bluemoon_db` khi khởi tạo dữ liệu lần đầu và lưu trong `mysql/data` (Git bỏ qua). Nếu đã có container hoặc dữ liệu MySQL cũ, kiểm tra phiên bản, cổng và mount trước khi đổi image. `--no-recreate` giữ container đang có. Kiểm tra kết nối JDBC hoặc truy vấn `SELECT 1` trước khi chạy Backend.

## 2. Cấu hình và khởi động backend

Mở một PowerShell riêng từ gốc repo. Chọn JDK 17 cho phiên terminal hiện tại, rồi xác minh Java/Maven:

```powershell
cd Backend
$env:JAVA_HOME = '<thư mục cài JDK 17>'
$env:Path = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:Path
java -version
.mvnw.cmd -version
```

Lần chạy đầu Wrapper tải Maven 3.9.9. Nếu lỗi do đường dẫn cache Windows chứa dấu cách, Wrapper hiện gọi đường dẫn `mvn.cmd` thiếu dấu ngoặc kép. Khi Maven đã tải xong, gọi lệnh qua PowerShell bằng đường dẫn đầy đủ lấy từ cache:

```powershell
$mavenCache = Join-Path $env:USERPROFILE '.m2/wrapper/dists/apache-maven-3.9.9'
$mvn = Get-ChildItem -LiteralPath $mavenCache -Recurse -Filter mvn.cmd -File |
    Select-Object -First 1
& $mvn.FullName -version
& $mvn.FullName -B -ntp -DskipTests package
```

Kết quả `-version` cần ghi Maven 3.9.9 và Java 17. Nếu dùng cách gọi trực tiếp này, dùng `& $mvn.FullName spring-boot:run` thay cho Wrapper ở bước chạy.

Đặt các biến ở terminal hoặc tạo `Backend/.env.local` dưới dạng `TÊN=giá_trị`. Cấp `DB_URL` và `DB_USERNAME` rõ ràng cho MySQL local. `DB_PASSWORD` phải khớp mật khẩu tài khoản đó. Đặt `APP_JWT_SECRET` là khóa HMAC ngẫu nhiên dạng Base64, tối thiểu 32 byte trước khi mã hóa. Dùng cùng khóa qua các lần chạy nếu muốn JWT đang dùng còn hợp lệ. Spring Boot cần nhận các biến trong tiến trình. Với file local, nạp các dòng liên quan mà không in giá trị:

```powershell
$allowed = @(
    'DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'APP_JWT_SECRET', 'MAIL_USERNAME', 'MAIL_PASSWORD',
    'BLUEMOON_BOOTSTRAP_ADMIN_ENABLED', 'BLUEMOON_BOOTSTRAP_ADMIN_USERNAME',
    'BLUEMOON_BOOTSTRAP_ADMIN_PASSWORD', 'BLUEMOON_BOOTSTRAP_ADMIN_EMAIL'
)
Get-Content -LiteralPath .env.local | ForEach-Object {
    $name, $value = $_ -split '=', 2
    if ($name -in $allowed) {
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
    }
}
```

Chỉ cần cấu hình SMTP khi kiểm tra gửi OTP.

Khởi động backend:

```powershell
.\mvnw.cmd spring-boot:run
```

### Tạo quản trị viên đầu tiên

Bootstrap mặc định tắt. Chỉ bật khi chuẩn bị database chưa có tài khoản quản trị và trước khi mở truy cập vào hệ thống. Cấp các biến `BLUEMOON_BOOTSTRAP_ADMIN_*` từ kho bí mật của môi trường chạy hoặc từ file `Backend/.env.local` được giữ riêng trên máy. Dùng mật khẩu ngẫu nhiên riêng cho môi trường, ít nhất 16 ký tự và tối đa 72 byte UTF-8. Tên tài khoản từ 3 đến 64 ký tự ASCII, bắt đầu bằng chữ cái hoặc chữ số, có thể chứa dấu chấm, gạch ngang và gạch dưới. Dùng địa chỉ email thuộc quyền quản lý của đơn vị triển khai và chưa liên kết với hồ sơ khác.

Thêm profile `admin-bootstrap` vào `SPRING_PROFILES_ACTIVE` của phiên chạy và khởi động một lần với `BLUEMOON_BOOTSTRAP_ADMIN_ENABLED=true`. Khi chưa có quản trị viên, ứng dụng tạo tài khoản với mật khẩu đã băm và hồ sơ liên kết trong cùng giao dịch. Cấu hình thiếu hoặc sai, bật ngoài profile cấp tài khoản, hoặc tên/email bị trùng khi cần tạo admin đầu tiên, sẽ làm khởi động thất bại. Tài khoản quản trị đã tồn tại được giữ nguyên, kể cả khi đang vô hiệu hóa.

Sau khi xác nhận đăng nhập, bỏ các biến `BLUEMOON_BOOTSTRAP_ADMIN_*` khỏi môi trường chạy và gỡ profile `admin-bootstrap`. Nếu nạp file local trong PowerShell, xóa các dòng bootstrap khỏi file và mở phiên terminal mới trước khi khởi động lại. Việc sửa file không tự xóa các biến đã nạp vào tiến trình cũ. Với database đã từng được seed bởi bản cũ, người vận hành cần đổi thông tin xác thực của tài khoản seed hoặc vô hiệu hóa tài khoản đó qua quy trình quản trị trước khi đưa hệ thống vào sử dụng. Bản nâng cấp giữ dữ liệu tài khoản hiện có.

### Cấu hình SePay

`main` đã tích hợp `PaymentService` của TV4. Cấu hình các biến sau khi kiểm thử thanh toán trong môi trường được phê duyệt.

| Biến | Mục đích |
| --- | --- |
| `SEPAY_ACCOUNT_NUMBER` | Số tài khoản nhận tiền dùng để tạo QR |
| `SEPAY_BANK_NAME` | Tên ngân hàng hiển thị trong thông tin thanh toán |
| `SEPAY_BANK_CODE` | Mã ngân hàng dùng để tạo QR |
| `SEPAY_API_KEY` | Khóa dành cho tích hợp gọi API SePay sau này. Có thể để trống vì `PaymentService` hiện chưa dùng |
| `SEPAY_WEBHOOK_API_KEY` | Khóa để backend xác thực webhook đến qua header `Authorization: Apikey <khóa webhook>` |
| `SEPAY_QR_URL` | URL gốc tạo QR. Có thể bỏ qua để dùng `https://qr.sepay.vn/img` |

Đặt biến trong một PowerShell riêng trước khi chạy backend. `$env:` chỉ đặt biến cho phiên hiện tại và các tiến trình con. Nhập khóa qua prompt ẩn và dùng giá trị mẫu khi kiểm thử bằng mock.

```powershell
$env:SEPAY_ACCOUNT_NUMBER = '<số tài khoản nhận tiền>'
$env:SEPAY_BANK_NAME = '<tên ngân hàng>'
$env:SEPAY_BANK_CODE = '<mã ngân hàng>'
# $env:SEPAY_QR_URL = '<URL gốc tạo QR tùy chọn>'

$sepaySecretNames = @('SEPAY_WEBHOOK_API_KEY')
# $sepaySecretNames += 'SEPAY_API_KEY'  # Chỉ khi cần cho tích hợp API sau này.
foreach ($sepaySecretName in $sepaySecretNames) {
    $sepaySecret = Read-Host "Nhập $sepaySecretName" -AsSecureString
    try {
        $sepaySecretValue = [pscredential]::new($sepaySecretName, $sepaySecret).GetNetworkCredential().Password
        [Environment]::SetEnvironmentVariable($sepaySecretName, $sepaySecretValue, 'Process')
    } finally {
        $sepaySecret.Dispose()
        Remove-Variable sepaySecretValue -ErrorAction SilentlyContinue
    }
}
```

Sau khi dừng backend, dọn biến tạm trong cùng PowerShell hoặc đóng phiên đó.

```powershell
Remove-Item Env:SEPAY_ACCOUNT_NUMBER, Env:SEPAY_BANK_NAME, Env:SEPAY_BANK_CODE, `
    Env:SEPAY_API_KEY, Env:SEPAY_WEBHOOK_API_KEY, Env:SEPAY_QR_URL -ErrorAction SilentlyContinue
```

Kiểm thử mock dùng dữ liệu giả và webhook mô phỏng. Xác minh SePay thực tế cần bản tích hợp TV4, cấu hình tài khoản nhận tiền và endpoint webhook mà SePay truy cập được để đối soát một giao dịch thử từ QR đến cập nhật hóa đơn. SePay E2E **NOT RUN** trong TV5-COORD-02.

### Chạy kiểm thử tích hợp backend

Các test Spring tích hợp hiện có dùng profile `test`. Chạy suite trên `bluemoon_test` bằng tài khoản `bluemoon_tester` đã chuẩn bị theo kế hoạch kiểm thử. Tuyệt đối không chạy integration test trên `bluemoon_db` hoặc dùng `DB_URL` để cấu hình datasource test. [Kế hoạch kiểm thử](docs/TEST_PLAN.md#chạy-suite-backend-với-mysql-cô-lập)

Chạy từ thư mục `Backend` trong một PowerShell riêng. Ví dụ tạo khóa JWT ngẫu nhiên cho tiến trình test và dọn các biến tạm khi kết thúc.

```powershell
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
    Remove-Item Env:TEST_DB_URL, Env:TEST_DB_USERNAME, Env:TEST_DB_PASSWORD, Env:APP_JWT_SECRET -ErrorAction SilentlyContinue
    if ($testPassword) { $testPassword.Dispose() }
}
```

Nếu Wrapper gặp lỗi đường dẫn trên Windows, thay dòng chạy test bằng `& $mvn.FullName -B -ntp test` theo cách tìm Maven ở trên.

## 3. Khởi động frontend

Mở terminal khác:

```powershell
cd FrontEnd
if (-not (Test-Path -LiteralPath .env)) {
    Copy-Item .env.example .env
}
npm.cmd ci
npm.cmd ls react-error-overlay
npm.cmd run build
npm.cmd start
```

`REACT_APP_API_BASE_URL` là địa chỉ gốc của Backend, mặc định local là `http://localhost:9090`. Frontend tự thêm `/api` ở nơi cần thiết. Frontend dev mặc định dùng cổng 3000.

## GitHub Actions CI

Workflow **BlueMoon CI** chạy hai job độc lập trên Ubuntu 24.04. Backend dùng Temurin 17, Maven Wrapper 3.9.9 và MySQL 8.4.13.1 riêng cho mỗi lượt chạy. Profile `test` dùng `bluemoon_test`, tài khoản giới hạn trong schema đó và khóa JWT sinh riêng cho lượt chạy. CI không cần cấu hình SMTP hay SePay thật.

Frontend dùng Node.js 24 LTS và npm 10.8.2. Jest chạy với `CI=true`. Bước production build dùng `CI=false` để cảnh báo ESLint hiện có không làm dừng build.

Trên GitHub, mở **Actions → BlueMoon CI**, chọn lượt chạy theo commit rồi mở từng job để xem log. Artifact `backend-surefire` chứa bản XML đã lọc khi Surefire tạo được report và được giữ 7 ngày. Trên pull request vào `main`, xem trạng thái hai job trong tab **Checks**.

INT-05B **STATIC VERIFIED**. GitHub Actions runtime **NOT RUN**, chờ INT-05C.

## Lỗi thường gặp

- **`npm ci` báo `EUSAGE` ở `react-error-overlay`.** Kiểm tra đang dùng cặp `package.json` và `package-lock.json` đã đồng bộ. Baseline này dùng `react-error-overlay@6.1.0` qua `react-scripts@5.0.1` và `react-dev-utils@12.0.1`.
- **Không tìm thấy `react-scripts`.** Kiểm tra `npm.cmd ci` đã hoàn thành trước khi build hoặc start.
- **Docker CLI hoặc credential helper không được tìm thấy.** Mở terminal mới sau khi Docker Desktop chạy và kiểm tra `docker version`, `docker compose version`. Docker CLI và helper cần có trong PATH của terminal.
- **MySQL chưa kết nối được.** Kiểm tra `docker compose ps mysql`, cổng loopback, schema và biến DB. Mật khẩu đặt trong `mysql/.env` chỉ được MySQL áp dụng lúc khởi tạo dữ liệu mới.

## Biến môi trường backend

| Biến | Bắt buộc | Mục đích |
| --- | --- | --- |
| `DB_URL` | Có | JDBC URL của MySQL theo môi trường |
| `DB_USERNAME` | Có | Tài khoản MySQL theo môi trường |
| `DB_PASSWORD` | Có | Mật khẩu MySQL |
| `APP_JWT_SECRET` | Có | Khóa JWT dạng Base64, tối thiểu 256 bit |
| `MAIL_USERNAME` | Không | Tài khoản gửi email OTP |
| `MAIL_PASSWORD` | Không | Mật khẩu ứng dụng SMTP |
| `BLUEMOON_BOOTSTRAP_ADMIN_ENABLED` | Không, mặc định `false` | Bật khởi tạo quản trị viên đầu tiên |
| `BLUEMOON_BOOTSTRAP_ADMIN_USERNAME` | Khi bật bootstrap | Tên tài khoản quản trị đầu tiên |
| `BLUEMOON_BOOTSTRAP_ADMIN_PASSWORD` | Khi bật bootstrap | Mật khẩu lấy từ kho bí mật hoặc cấu hình local riêng |
| `BLUEMOON_BOOTSTRAP_ADMIN_EMAIL` | Khi bật bootstrap | Email cho hồ sơ quản trị liên kết |

Khi triển khai ở nơi khác, cấu hình các biến tương ứng trong môi trường chạy; không dùng mật khẩu local mặc định.
