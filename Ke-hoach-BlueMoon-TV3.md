# Kế hoạch chạy BlueMoon và phát triển nghiệp vụ hóa đơn

**Thành (TV3) · Nhánh `feature/tv3-billing` · 04/12/2026**

Mốc đầu tiên: đăng nhập bằng tài khoản quản trị local, mở **Bill Management**, lọc hóa đơn và thấy API trả về thành công. Chưa cần viết code để đạt mốc này.

## 1. Chuẩn bị máy Windows

Kế hoạch TV3 dùng cấu hình và tài liệu nhóm trên `origin/main` tại commit `88d6947` làm chuẩn. Đã xác nhận Java và javac 17, Node.js, npm, Docker Compose và Docker Engine hoạt động. Nếu đã cài công cụ nào, kiểm tra phiên bản trước khi cài lại.

| Công cụ | Cách cài | Dùng cho |
|---|---|---|
| [Temurin JDK 17](https://adoptium.net/temurin/releases/?version=17) | Chọn Windows, JDK 17 (không phải JRE), bộ cài MSI đúng kiến trúc máy. Bật PATH và JAVA_HOME nếu trình cài có tùy chọn. | Backend Java |
| [Node.js và npm](https://nodejs.org/en/download) | Dùng phiên bản nhóm đang chạy ổn; nếu chưa chốt, chọn bản LTS cho Windows. npm đi kèm Node.js. | Frontend React |
| [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/) | Cài cho Windows với WSL 2. Mở Docker Desktop và đợi engine khởi động. Nếu báo lỗi WSL, xem `wsl --status` và làm theo hướng dẫn của Docker. | MySQL local |

Không cần cài riêng Maven, MySQL Server hay npm. Repo có Maven Wrapper và cấu hình Docker Compose. Chưa cần SMTP để thử hóa đơn bằng tài khoản admin.

Đóng và mở lại VS Code, chọn **Terminal → New Terminal → PowerShell**. Chạy:

```powershell
java -version
javac -version
node -v
npm.cmd -v
docker compose version
docker info --format '{{.ServerVersion}}'
```

**Kiểm tra:** Java và javac cùng báo 17; Node, npm và Compose in được phiên bản; lệnh cuối kết nối được Docker Engine. Lần chạy đầu cần mạng để tải image và thư viện.

## 2. Terminal 1 — MySQL riêng của TV3 trên cổng 3307

```powershell
cd 'D:\ktpm\-BlueMoon\mysql'
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

Theo [cấu hình MySQL của dự án](./mysql/docker-compose.yml), dùng image `mysql` không ghim phiên bản, dùng database `bluemoon_db`. Trên máy Thành, [override local](./mysql/.env.tv3.compose.yaml) thay cổng mặc định bằng `127.0.0.1:3307:3306` và dùng volume riêng `bluemoon-tv3_db`. MySQL80 của Windows giữ cổng 3306; không dùng thư mục dữ liệu cũ.

Lần đầu, đặt `MYSQL_ROOT_PASSWORD` thành mật khẩu local riêng, lưu rồi đóng Notepad. Nếu DB đã khởi tạo, dùng mật khẩu hiện có: đổi file môi trường không tự đổi mật khẩu trong DB. Không đưa mật khẩu hoặc file môi trường lên Git.

```powershell
$composeTV3 = @('-f', 'docker-compose.yml', '-f', '.env.tv3.compose.yaml')
docker compose @composeTV3 up -d
docker compose @composeTV3 ps
docker compose @composeTV3 exec mysql mysql -u root -p -D bluemoon_db -e "SELECT DATABASE();"
```

Nhập mật khẩu khi được hỏi. **Đạt khi** truy vấn trả về `bluemoon_db`. Nếu container vừa lên nhưng DB chưa sẵn sàng, xem `docker compose @composeTV3 logs --tail 30 mysql` rồi thử lại.

## 3. Terminal 2 — Backend trên cổng 9090

Mở terminal mới bằng nút **+**. Nhập đúng mật khẩu MySQL ở bước 2. Các biến dưới đây chỉ có hiệu lực trong terminal này.

```powershell
cd 'D:\ktpm\-BlueMoon\Backend'
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3307/bluemoon_db'
$env:DB_USERNAME = 'root'
$dbCredential = Get-Credential -UserName root -Message 'Nhập mật khẩu MySQL local'
$env:DB_PASSWORD = $dbCredential.GetNetworkCredential().Password

$jwtBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($jwtBytes)
$rng.Dispose()
$env:APP_JWT_SECRET = [Convert]::ToBase64String($jwtBytes)

.\mvnw.cmd -v
.\mvnw.cmd spring-boot:run
```

**Đạt khi** Maven dùng Java 17 và log xác nhận Spring Boot đã khởi động trên cổng 9090. Giữ terminal mở. Nếu có lỗi xác thực MySQL, đối chiếu bằng truy vấn ở bước 2 trước khi sửa bất kỳ cấu hình nào. Nếu tạo khóa JWT mới, đăng nhập lại ở frontend.

## 4. Terminal 3 — Frontend trên cổng 3000

```powershell
cd 'D:\ktpm\-BlueMoon\FrontEnd'
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
npm.cmd ci
```

Sau khi cài thành công, chạy `npm.cmd start`. Dùng `npm ci` vì repo có lockfile. Giữ `REACT_APP_API_BASE_URL=http://localhost:9090`, không thêm `/api` vào cuối.

**Đạt khi** mở được [http://localhost:3000](http://localhost:3000). Nếu React đề nghị dùng 3001, kiểm tra ứng dụng nào đang chiếm 3000 trước: cấu hình CORS của backend cho phép frontend local tại 3000.

## 5. Xác nhận luồng hóa đơn

1. Đăng nhập bằng tài khoản admin của môi trường local. Với DB mới, backend có bước khởi tạo tài khoản quản trị nếu chưa có.
2. Mở **Bill Management**. Nhấn **F12 → Network → Fetch/XHR**, tải lại trang và thử bộ lọc theo căn hộ hoặc trạng thái.
3. Kiểm tra request danh sách/lọc. HTTP 200 với danh sách rỗng là hợp lệ trên DB mới. Nếu 401/403, kiểm tra đăng nhập và quyền; nếu connection refused, kiểm tra Terminal 2.
4. Kiểm tra trạng thái repo: `git -C 'D:\ktpm\-BlueMoon' status --short --branch`. Nếu lockfile hoặc file được theo dõi thay đổi ngoài dự kiến, xem diff; không tự commit.

**Ngày làm việc tiếp theo:** mở Docker Desktop → khai báo lại `$composeTV3` như bước 2 trong terminal MySQL rồi chạy `docker compose @composeTV3 up -d` → đặt lại biến backend nếu dùng terminal mới và chạy Maven Wrapper → chạy `npm.cmd start` trong frontend. Không sao chép lại cấu hình hay cài lại dependency mỗi ngày. Khi nghỉ, nhấn Ctrl+C ở frontend và backend, rồi dùng `docker compose @composeTV3 stop` trong terminal MySQL để giữ dữ liệu.

## 6. Kế hoạch công việc của Thành sau khi chạy được dự án

| Ưu tiên | Việc cần làm | Kết quả cần đạt |
|---|---|---|
| 1 · Kiểm tra hiện trạng | Chạy T05 trên DB thử: dùng một căn hộ giả, tạo hóa đơn, lọc theo căn/hạn/trạng thái, thử dữ liệu sai, sửa tiền/hạn rồi xóa hóa đơn thử. Đối chiếu cả trang quản trị và hồ sơ căn hộ. | Đối chiếu UI, API và DB: tiền, hạn, số căn trên bill và danh sách bill của căn phải nhất quán sau sửa/xóa. |
| 2 · Chốt BILL-01 với TV2 | Dùng ví dụ một căn, một kỳ, một phí bắt buộc và một khoản đóng góp tự nguyện. Hỏi khóa hộ/căn hộ, nguồn đơn giá, thời điểm sinh phí và thế nào là tạo trùng. | Có ví dụ đầu vào và kết quả kỳ vọng được thống nhất. |
| 3 · Chốt BILL-02 liên module | TV1: ai được đọc/ghi. TV4: trạng thái, QR, xác nhận tay và xử lý hóa đơn đã trả. TV5: route, API và phản hồi khi lập lô lỗi giữa chừng. | Các bên duyệt hành vi và file dùng chung bị ảnh hưởng. API contract và ERD chưa duyệt vẫn là DRAFT. |
| 4 · Làm một hóa đơn | Khi được giao triển khai, nối một khoản thu với một đợt và lập hóa đơn cho một căn trước. | Tiền, hạn, loại khoản, căn hộ khớp dữ liệu đã duyệt; luồng xem cũ vẫn hoạt động. |
| 5 · Lập lô và tích hợp | Chạy T06: gửi cùng lô hai lần, thử lại sau lỗi một phần. Nối hai màn tiện ích khi API sẵn sàng; cùng TV4/TV5 thử luồng admin lập → cư dân xem → xác nhận. | Không tạo trùng theo khóa đã duyệt; tổng tiền và số hóa đơn khớp sau khi thử lại. |

**Phạm vi:** TV3 phụ trách khoản thu, đợt thu, đóng góp, hóa đơn và UI quản trị tương ứng. Theo phân công, TV3 phụ trách chính 21 file, gồm 7 OWNER và 14 SHARED. Tra FILE_OWNERSHIP.md trước khi sửa; không mặc định file SHARED là quyền sửa riêng. Hai màn hình tạo lô và điện nước chưa nối đầy đủ, nên không dùng chúng làm tiêu chí xác nhận máy đã cài đúng.

**API cần đối chiếu:** T05 bắt đầu từ `/api/admin/bills` và `GET /api/bills/filter`. Với T06, hai màn tiện ích có lời gọi `GET /api/utility-bills`, `POST /api/utility-bills/generate`, `GET /api/fee-units` và `POST /api/bills/batch`; chưa coi đây là API hoạt động. TV3 cùng TV2/TV5 chốt quyền, đầu vào, kết quả và lỗi trước khi nối route. TV3 giữ luồng QR/xác nhận tay hiện có khi sửa bill; TV4 chủ trì giao dịch và đối soát SePay.

## 7. Kiểm thử và bàn giao

- **T05–T06 (TV3 cùng TV2, TV5):** dùng DB thử riêng và dữ liệu giả; chuẩn bị hai căn, hai cư dân, hóa đơn chưa trả/đã trả ở các kỳ khác nhau. Đối với T06, ghi rõ khóa chống trùng và kết quả mong đợi khi thử lại trước khi đánh giá.
- **T07–T08 (TV4 chủ trì):** TV3 đối chiếu trạng thái bill khi giao dịch mô phỏng hợp lệ, lặp hoặc sai tiền; phân biệt xác nhận tay với xác nhận từ nhà cung cấp. So khớp lịch sử và tổng thu theo kỳ, không dùng giao dịch thật.
- **T10 (TV5 chủ trì):** theo dõi cùng nhóm từ lúc admin lập bill, cư dân xem và thanh toán đến khi admin xem thống kê. Ghi bằng chứng từng bước, không coi việc tải được màn hình là đã thanh toán thành công.
- **Ghi kết quả:** các ca trên là kế hoạch, chưa được xác minh bởi bản cập nhật này. Mỗi ca ghi commit, môi trường, dữ liệu giả, thao tác, kỳ vọng, thực tế và trạng thái `NOT RUN`, `PASS`, `FAIL` hoặc `BLOCKED`. Nếu bị chặn, ghi API/quyết định còn thiếu và người phối hợp.
- **PR vào main:** với nhiệm vụ mới dùng nhánh theo quy ước, ví dụ `feat/tv3/bill-cycle`. Chỉ stage file thuộc nhiệm vụ. Trong PR ghi BILL-01/BILL-02, file SHARED và người review, thay đổi API/ERD, lệnh đã chạy và kết quả; ghi quyết định liên module vào nhật ký nhóm hoặc PR.

**Nguồn đối chiếu:** [README](./README.md), [hướng dẫn local](./LOCAL_SETUP.md), [hướng dẫn nhóm tại commit đã đọc](https://github.com/tuyennt-hust/-BlueMoon/blob/88d6947/AGENTS.md) và [bộ tài liệu trên main tại cùng commit](https://github.com/tuyennt-hust/-BlueMoon/tree/88d6947/docs). Không cần đổi nhánh để tra: ví dụ `git show origin/main:docs/FILE_OWNERSHIP.md` hoặc `git show origin/main:docs/TEST_PLAN.md`.
