# Hướng dẫn làm việc với dự án BlueMoon

Áp dụng cho cả 5 thành viên và trợ lý AI dùng trong VS Code. Trao đổi và giải thích bằng tiếng Việt. Giữ tên class, hàm, biến và thuật ngữ kỹ thuật theo quy ước hiện có.

Thành viên BlueMoon gồm TV1 (Vinh), TV2 (Vũ), TV3 (Thành), TV4 (Phúc), TV5 (Tuyền).

## Trước khi làm việc

1. Kiểm tra nhánh và `git status --short --branch`. Giữ lại thay đổi đang có của người khác.
2. Đọc [bối cảnh dự án](docs/PROJECT_CONTEXT.md), [nhật ký công việc](docs/TASK_LOG.md), [phân công](docs/TEAM_ASSIGNMENT.md) và [quyền phụ trách file](docs/FILE_OWNERSHIP.md). Đọc thêm [yêu cầu](docs/REQUIREMENTS.md), [API contract](docs/API_CONTRACT.md), [ERD](docs/ERD.md) và [kế hoạch kiểm thử](docs/TEST_PLAN.md) khi công việc liên quan.
3. Xác định mã thành viên (TV1–TV5), nhiệm vụ và file được phép sửa. Nếu chưa rõ người phụ trách và việc sửa phụ thuộc vào quyền đó, xác nhận trước.
4. Đọc mã liên quan để kiểm tra giả thiết. Tài liệu, mapping, import hoặc test hiện diện chỉ là bằng chứng tĩnh cho tới khi có kết quả chạy.

## Quyền sửa và thay đổi mã

- `OWNER` được chủ động sửa trong phạm vi module. Với `SHARED`, thống nhất cùng người quản lý chính và thành viên bị ảnh hưởng trước khi sửa. Dùng `DEPENDENCY` để đọc. Với `LEGACY` và `UNASSIGNED`, xác minh nơi sử dụng và quyền sửa trước khi thay đổi.
- Giữ kiến trúc Java 17, Spring Boot, Maven và MySQL ở `Backend/`, React, Chakra UI và Axios ở `FrontEnd/`. Cấu hình MySQL local ở `mysql/docker-compose.yml` và cấu hình backend. Làm từng thay đổi nhỏ và giữ các chức năng hiện có. Với thay đổi kiến trúc, dependency lớn hoặc xóa chức năng, báo lý do, phạm vi và kế hoạch, rồi chờ người có thẩm quyền đồng ý.
- Xin phép trước khi thao tác phá hủy dữ liệu. Giữ API contract hoặc ERD chưa được nhóm thống nhất ở trạng thái **DRAFT** và ghi người cần duyệt.
- Khi có thay đổi đáng kể, ghi kết quả vào [nhật ký](docs/TASK_LOG.md). Cập nhật [bối cảnh](docs/PROJECT_CONTEXT.md) nếu bối cảnh hoặc thiết kế thay đổi. Nêu file đã sửa, lý do, lệnh kiểm tra đã chạy và phần còn chưa kiểm chứng.

## Dùng AI trên từng máy

- Mỗi thành viên mở thư mục gốc của repo trong VS Code và kiểm tra trợ lý đang dùng đã nhận được hướng dẫn này. Nếu trợ lý không tự đọc file, cung cấp đường dẫn tương đối của tài liệu cần đọc trong yêu cầu.
- Khi giao việc cho AI, ghi mã TV, mã việc, nhánh, kết quả cần đạt, file dự kiến sửa và các file dùng chung đã được đồng ý. Đọc quy tắc riêng cho từng thành viên trong [phân công](docs/TEAM_ASSIGNMENT.md).
- Chỉ chia sẻ ngữ cảnh cần thiết. Giữ file môi trường thật, thông tin xác thực, dữ liệu cá nhân và log chứa dữ liệu đó ngoài chat AI, mã nguồn, commit và PR. Dùng dữ liệu giả khi mô tả ca kiểm thử.
- Thành viên chịu trách nhiệm rà từng diff do AI tạo và xác nhận kết quả kiểm tra. AI chỉ chạy thao tác Git thay đổi trạng thái khi người giao việc yêu cầu rõ. Thực hiện nhánh, commit, push và review theo [quy trình Git](docs/GIT_WORKFLOW.md).
