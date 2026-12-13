# BlueMoon

BlueMoon là ứng dụng quản lý chung cư với các khu vực dành cho quản trị viên và cư dân. Repository gồm backend Spring Boot, frontend React và cấu hình MySQL chạy local.

## Công nghệ

- Backend: Java 17, Spring Boot, Maven, Spring Security, Spring Data JPA, JWT.
- Frontend: React 18, Chakra UI, Axios.
- Database: MySQL qua Docker Compose.

Demo V1.0 chạy backend JAR bằng Java 17 trên Windows, frontend React bằng dev server và MySQL trong Docker Desktop. Sau khi cài gói frontend và cấu hình schema, chạy `.\BlueMoon.ps1 Start` từ thư mục gốc. Launcher dùng Maven Wrapper để chuẩn bị JAR mặc định khi thiếu hoặc cũ. Xem [LOCAL_SETUP.md](LOCAL_SETUP.md) để cấu hình và vận hành.

`Backend/Dockerfile` được giữ làm phương án đóng gói backend. Quy trình demo dùng JAR trên Windows. Việc xác nhận image triển khai và quét đúng digest vẫn cần bằng chứng riêng.

## Chạy local

Xem [LOCAL_SETUP.md](LOCAL_SETUP.md) để cấu hình MySQL, biến môi trường backend và frontend.

## Cấu trúc

- `Backend/`: API, nghiệp vụ và tích hợp MySQL.
- `FrontEnd/`: giao diện admin/cư dân.
- `mysql/`: cấu hình Docker Compose cho MySQL.

Frontend dùng npm. `FrontEnd/package-lock.json` là lockfile chuẩn để các thành viên cài cùng bộ dependency; sau khi có lockfile trong repo, dùng `npm ci` để cài đặt.
