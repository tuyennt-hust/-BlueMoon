# Chạy BlueMoon trên máy local

Các file `.env` thật và giá trị môi trường chỉ dùng trên máy cá nhân; không commit chúng. Tạo cấu hình từ các file `.env.example` và thay giá trị mẫu bằng cấu hình riêng.

## Baseline đã kiểm tra trên Windows

| Công cụ | Phiên bản |
| --- | --- |
| JDK | Eclipse Temurin 17.0.21.1. Dùng JDK 17 cho dự án |
| Maven | 3.9.9 qua Maven Wrapper |
| Node.js / npm | 20.18.0 / 10.8.2. Đây là baseline kiểm tra, phiên bản LTS dùng chung còn chờ nhóm thống nhất |
| Docker / Compose | 29.10.1 / 5.8.1 |
| MySQL | Image `mysql:8.4.13.1` |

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

Đặt các biến ở terminal hoặc tạo `Backend/.env.local` dưới dạng `TÊN=giá_trị`. `DB_PASSWORD` phải khớp mật khẩu MySQL local. Đặt `APP_JWT_SECRET` là khóa HMAC ngẫu nhiên dạng Base64, tối thiểu 32 byte trước khi mã hóa. Dùng cùng khóa qua các lần chạy nếu muốn JWT đang dùng còn hợp lệ. Spring Boot cần nhận các biến trong tiến trình. Với file local, nạp các dòng liên quan mà không in giá trị:

```powershell
$allowed = @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'APP_JWT_SECRET', 'MAIL_USERNAME', 'MAIL_PASSWORD')
Get-Content -LiteralPath .env.local | ForEach-Object {
    $name, $value = $_ -split '=', 2
    if ($name -in $allowed) {
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
    }
}
```

Chỉ cần cấu hình SMTP khi kiểm tra gửi OTP. Để chạy `.mvnw.cmd test` hoặc `& $mvn.FullName -B -ntp test`, dùng một schema MySQL thử riêng qua `DB_URL`. Test khởi tạo Spring context và có thể tạo bảng, seed dữ liệu.

Khởi động backend:

```powershell
.\mvnw.cmd spring-boot:run
```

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

## Lỗi thường gặp

- **`npm ci` báo `EUSAGE` ở `react-error-overlay`.** Kiểm tra đang dùng cặp `package.json` và `package-lock.json` đã đồng bộ. Baseline này dùng `react-error-overlay@6.1.0` qua `react-scripts@5.0.1` và `react-dev-utils@12.0.1`.
- **Không tìm thấy `react-scripts`.** Kiểm tra `npm.cmd ci` đã hoàn thành trước khi build hoặc start.
- **Docker CLI hoặc credential helper không được tìm thấy.** Mở terminal mới sau khi Docker Desktop chạy và kiểm tra `docker version`, `docker compose version`. Docker CLI và helper cần có trong PATH của terminal.
- **MySQL chưa kết nối được.** Kiểm tra `docker compose ps mysql`, cổng loopback, schema và biến DB. Mật khẩu đặt trong `mysql/.env` chỉ được MySQL áp dụng lúc khởi tạo dữ liệu mới.

## Biến môi trường backend

| Biến | Bắt buộc | Mục đích |
| --- | --- | --- |
| `DB_URL` | Không, mặc định local | JDBC URL của MySQL |
| `DB_USERNAME` | Không, mặc định `root` | Tài khoản MySQL |
| `DB_PASSWORD` | Có | Mật khẩu MySQL |
| `APP_JWT_SECRET` | Có | Khóa JWT dạng Base64, tối thiểu 256 bit |
| `MAIL_USERNAME` | Không | Tài khoản gửi email OTP |
| `MAIL_PASSWORD` | Không | Mật khẩu ứng dụng SMTP |

Khi triển khai ở nơi khác, cấu hình các biến tương ứng trong môi trường chạy; không dùng mật khẩu local mặc định.
