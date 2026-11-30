# Chạy BlueMoon trên máy local

Các file `.env` thật và giá trị môi trường chỉ dùng trên máy cá nhân; không commit chúng. Tạo cấu hình từ các file `.env.example` và thay giá trị mẫu bằng cấu hình riêng.

## 1. Khởi động MySQL

Trong PowerShell:

```powershell
cd mysql
Copy-Item .env.example .env
```

Mở `mysql/.env`, đặt `MYSQL_ROOT_PASSWORD` thành mật khẩu local của bạn, rồi chạy:

```powershell
docker compose up -d
```

Compose tự tạo database `bluemoon_db` và lưu dữ liệu trong `mysql/data` (được Git bỏ qua).

## 2. Cấu hình và khởi động backend

Mở một PowerShell riêng, vào `Backend`, rồi đặt biến môi trường cho terminal đó. `DB_PASSWORD` phải trùng với `MYSQL_ROOT_PASSWORD` trong `mysql/.env`:

```powershell
cd Backend
$env:DB_URL = 'jdbc:mysql://localhost:3306/bluemoon_db'
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = '<same-local-password-as-mysql/.env>'
$env:APP_JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

`APP_JWT_SECRET` là khóa HMAC ở dạng Base64. Lệnh trên tạo khóa ngẫu nhiên cho phiên làm việc hiện tại; giữ nguyên biến đó khi khởi động lại backend nếu muốn token đang dùng còn hợp lệ. Không đưa khóa này lên Git.

Gửi OTP email chỉ hoạt động sau khi cấu hình thông tin SMTP trong terminal backend:

```powershell
$env:MAIL_USERNAME = '<your-sender-email>'
$env:MAIL_PASSWORD = '<email-app-password>'
```

Khởi động backend:

```powershell
.\mvnw.cmd spring-boot:run
```

## 3. Khởi động frontend

Mở terminal khác:

```powershell
cd FrontEnd
Copy-Item .env.example .env
npm install
npm start
```

`REACT_APP_API_BASE_URL` là địa chỉ gốc của backend; frontend tự thêm `/api` ở nơi cần thiết. `FrontEnd/package-lock.json` được quản lý cùng `package.json`; dùng `npm ci` sau khi lockfile đã có trong repo để cài đúng phiên bản thư viện.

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
