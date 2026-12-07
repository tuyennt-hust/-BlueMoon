# Quy trình Git và GitHub

Quy trình đề xuất cho nhóm 5 thành viên, mỗi người làm việc trên một máy với VS Code và trợ lý AI riêng. `main` là nhánh tích hợp. Mỗi nhiệm vụ dùng một nhánh và đi qua Pull Request (PR).

## Nhánh, commit và push

1. Kiểm tra `git status --short --branch` và nhánh đang mở trong VS Code. Giữ lại thay đổi đang có của mình và người khác. Xác nhận quyền phụ trách trong [FILE_OWNERSHIP.md](FILE_OWNERSHIP.md).
2. Cập nhật bản theo dõi GitHub bằng `git fetch origin`. Khi working tree sạch, chạy `git switch main` rồi `git pull --ff-only origin main`. Nếu có thay đổi local, lưu chúng an toàn trên nhánh phù hợp hoặc trong bản sao local trước khi cập nhật.
3. Tạo nhánh `<loại>/tv<n>/<mo-ta-ngan>`. Dùng `feat`, `fix`, `docs`, `test` hoặc `chore` theo nội dung. Ví dụ `docs/tv5/team-workspace`, `feat/tv3/bill-cycle`.
4. Stage từng file thuộc nhiệm vụ bằng `git add -- <đường-dẫn>`. Xem `git diff --staged --name-only`, `git diff --staged` và `git diff --staged --check`. Kiểm tra bí mật, dữ liệu cá nhân, thay đổi ngoài phạm vi và trạng thái DRAFT.
5. Commit theo dạng `<loại>(<module>): <mô tả ngắn>`, ví dụ `docs(team): thêm tài liệu làm việc BlueMoon`. Ưu tiên mỗi commit có một mục đích.
6. Push nhánh của nhiệm vụ bằng `git push -u origin <nhánh>` và mở PR vào `main`. Khi cần cập nhật từ `main`, lấy `origin/main` mới nhất và hợp nhất vào nhánh làm việc theo thỏa thuận. Giải quyết xung đột với người phụ trách file. Tránh viết lại lịch sử nhánh đã chia sẻ.

## Pull Request và review

- Mô tả mục tiêu, mã yêu cầu, module/file đã đổi, file `SHARED` và người phối hợp, contract/schema nếu thay đổi, lệnh kiểm tra và kết quả. Ghi các điểm DRAFT còn mở.
- Có ít nhất một thành viên khác review theo đề xuất này. PR thay đổi `SHARED` cần người quản lý chính và đại diện phần bị ảnh hưởng rà soát. Với thay đổi API/ERD, mời cả người phụ trách dữ liệu và bên gọi API liên quan.
- Chỉ merge khi mọi nhận xét cần xử lý đã được giải quyết và kiểm tra áp dụng đã được chạy hoặc ghi rõ lý do còn thiếu. Nhóm có thể bật bảo vệ `main` và yêu cầu PR sau khi thống nhất trên GitHub.
- Sau khi merge, cập nhật [nhật ký](TASK_LOG.md) cùng liên kết PR và kết quả kiểm thử. Mỗi thành viên cập nhật nhánh local trước khi bắt đầu công việc kế tiếp.

## Đề xuất điều chỉnh `.gitignore` — chờ duyệt

Lúc bắt đầu ngày 2026-12-02, `git check-ignore -v --no-index` cho thấy ba mẫu không neo đầu đường dẫn chặn `AGENTS.md`, `docs/PROJECT_CONTEXT.md` và `docs/TASK_LOG.md`. Mẫu PDF có dấu gạch chéo ngược ở cuối cũng chưa ignore đúng tên file. Lần kiểm tra cuối cho thấy working tree đã có sẵn phần đổi sang `/PROJECT_CONTEXT.md`, `/TASK_LOG.md`, bỏ mẫu `AGENTS.md` và chỉnh tên PDF. Git hiện nhìn thấy cả 10 Markdown cần chia sẻ. Hai bản local ở gốc, các tên DOCX/PDF, `.env` thật và dữ liệu MySQL local vẫn được ignore. Mẫu `.env.example` tiếp tục được phép theo dõi.

Rà phần diff `.gitignore` đang có trước khi stage. Có thể đổi chú thích khối Markdown local để phản ánh việc dùng chung `AGENTS.md`. Nếu chỉ giữ bản DOCX/PDF ở thư mục gốc thì dùng các mẫu có `/` đầu dòng dưới đây. Giữ các quy tắc khác.

```gitignore
# Bản ghi local trước khi chuyển tài liệu dùng chung sang docs/
/PROJECT_CONTEXT.md
/TASK_LOG.md

# Tài liệu học phần lưu local
/De tai bai tap lon.pdf
/Tai lieu bai tap.pdf
/De tai bai tap lon.docx
/Tai lieu bai tap.docx
```

Sau khi duyệt, `AGENTS.md` ở gốc và chín Markdown trong `docs/` cần được Git nhìn thấy. Hai bản local ở gốc tiếp tục bị ignore. Giữ các quy tắc hiện tại cho `.env`, `.env.*` và dữ liệu MySQL local, cùng ngoại lệ cho `.env.example` đã làm sạch. Kiểm tra các trường hợp đó với `git check-ignore -v --no-index -- <đường-dẫn>`. Kiểm tra thêm danh sách staged vì ignore chỉ chi phối file chưa được theo dõi.

## Đưa bộ tài liệu ban đầu lên GitHub

1. Duyệt bộ tài liệu và phần thay đổi `.gitignore` ở trên. Tại lần tạo bộ tài liệu, `main` local chậm hơn bản `origin/main` đang có một commit chỉ sửa `README.md`. Kiểm tra lại chênh lệch sau khi fetch.
2. Tạo nhánh `docs/tv5/team-workspace` để giữ bộ tài liệu đang có. Rà thay đổi ignore đã có và chỉ áp dụng phần bổ sung nếu nhóm duyệt. Kiểm tra lại với `git check-ignore`.
3. Stage rõ `AGENTS.md`, đúng chín file trong `docs/` của nhiệm vụ và phần `.gitignore` đã duyệt. Dùng stage theo phần nếu file ignore còn thay đổi của việc khác. Commit, rồi tích hợp `origin/main` mới nhất vào nhánh tài liệu và kiểm tra diff trước khi push.
4. Push nhánh và mở PR vào `main`. Mời TV1–4 rà phân công, các file giao nhau và điểm DRAFT thuộc module của họ. Sau khi merge, mỗi người cập nhật repo và dùng `AGENTS.md` làm điểm vào khi giao việc cho trợ lý.
