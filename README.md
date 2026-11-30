# BlueMoon

BlueMoon là ứng dụng quản lý chung cư với các khu vực dành cho quản trị viên và cư dân. Repository gồm backend Spring Boot, frontend React và cấu hình MySQL chạy local.

## Công nghệ

- Backend: Java 17, Spring Boot, Maven, Spring Security, Spring Data JPA, JWT.
- Frontend: React 18, Chakra UI, Axios.
- Database: MySQL qua Docker Compose.

## Chạy local

Xem [LOCAL_SETUP.md](LOCAL_SETUP.md) để cấu hình MySQL, biến môi trường backend và frontend.

Không commit file `.env` thật, mật khẩu database, thông tin SMTP hoặc JWT secret. Các file mẫu `.env.example` chỉ chứa cấu hình mẫu.

## Cấu trúc

- `Backend/`: API, nghiệp vụ và tích hợp MySQL.
- `FrontEnd/`: giao diện admin/cư dân.
- `mysql/`: cấu hình Docker Compose cho MySQL.

Frontend dùng npm. `FrontEnd/package-lock.json` là lockfile chuẩn để các thành viên cài cùng bộ dependency; sau khi có lockfile trong repo, dùng `npm ci` để cài đặt.
