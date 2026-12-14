# BlueMoon V1.0 — Kịch bản demo 7–10 phút

## Chuẩn bị một lần

- Windows PowerShell, Java 17, Node theo LOCAL_SETUP và Docker Desktop chạy MySQL bind 127.0.0.1:3306. Từ FrontEnd cài bằng `npm.cmd ci --legacy-peer-deps --no-audit --no-fund`.
- Sao lưu `Backend/.env.local` trước khi cấu hình. Dùng `DB_URL=jdbc:mysql://127.0.0.1:3306/bluemoon_showcase`, `DB_USERNAME=bm_showcase_local`, mật khẩu MySQL riêng và JWT secret Base64 theo LOCAL_SETUP. Tệp local bị Git bỏ qua. Bản sao trên máy này nằm trong `pre-showcase-env.dpapi`.
- Tài khoản nhập màn hình login: `showcase_admin` hoặc `showcase_resident_1` tới `showcase_resident_6`. Mật khẩu lưu bằng DPAPI trong `showcase-admin.dpapi` và `showcase-residents.dpapi` cùng thư mục báo cáo. Các file chỉ dùng được với tài khoản Windows hiện tại. Kiểm tra vai trò trước khi trình chiếu và không mở thông tin đăng nhập trên màn hình chia sẻ.

Chạy `.\scripts\showcase\Get-DemoAccount.ps1` rồi chọn số tài khoản. Script sao chép mật khẩu để dán vào Chrome và chỉ in tên đăng nhập. Chọn `0` cho admin, `1–6` cho cư dân. Tắt Clipboard history và đồng bộ clipboard của Windows khi dùng tính năng này. Sau khi dán, sao chép một đoạn văn bản khác để thay nội dung clipboard hiện tại.

Với máy chưa có cấu hình local, chạy đoạn sau từ repo root sau khi chuẩn bị MySQL user bằng chế độ mặc định. Lệnh từ chối ghi đè file sẵn có và giữ mật khẩu ngoài output.

```powershell
if (Test-Path -LiteralPath Backend/.env.local) { throw 'Preserve and review the existing configuration.' }
$secure = Get-Content target/final-06/showcase-db.dpapi -Raw | ConvertTo-SecureString
$dbPassword = [Net.NetworkCredential]::new('', $secure).Password
$jwt = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes([guid]::NewGuid().ToString('N')))
@(
    'DB_URL=jdbc:mysql://127.0.0.1:3306/bluemoon_showcase'
    'DB_USERNAME=bm_showcase_local'
    "DB_PASSWORD=$dbPassword"
    "APP_JWT_SECRET=$jwt"
) | Out-File -LiteralPath Backend/.env.local -Encoding ascii -NoClobber
Remove-Variable dbPassword, jwt, secure
```

## Khởi động hằng ngày

```powershell
.\BlueMoon.ps1 Start
.\BlueMoon.ps1 Status
# Sau demo
.\BlueMoon.ps1 Stop
```

Status phải báo schema `bluemoon_showcase` và cả hai dịch vụ ready. Nếu muốn ràng buộc rõ khi chạy, dùng `.\BlueMoon.ps1 Start -ExpectedSchema bluemoon_showcase`. Start chuẩn bị lại JAR mặc định khi cần. Nếu Windows chặn chạy script theo execution policy, xem cách chạy trong tiến trình PowerShell riêng tại LOCAL_SETUP. Stop giữ MySQL chạy.

## Kịch bản

1. **0–1 phút**. Mở `http://localhost:3000/auth/sign-in`, đăng nhập admin. Mở Tổng quan quản trị `/admin/data-tables`, giới thiệu các số liệu từ dataset local.
2. **1–3 phút**. Mở Quản lý căn hộ `/admin/apartment`, chọn một căn đã ở hoặc đang thuê, mở quản lý hộ. Mở Quản lý cư dân `/admin/resident` để xem cư dân tổng hợp. Giữ dữ liệu mẫu khi trình diễn.
3. **3–5 phút**. Mở Quản lý hóa đơn `/admin/bill`. Xem ba trạng thái hóa đơn, chuyển tab **Đợt thu & Phí chờ ban đầu** để phân biệt đợt OPEN/CLOSED. Mức phí ô tô trong danh mục là 1.200.000 đồng/xe/tháng. Sáu đợt thu tùy chọn không sinh các hóa đơn showcase đã nhập riêng.
4. **5–8 phút**. Dùng cửa sổ riêng cho `showcase_resident_1`. Mở `/user/profile` và `/user/payment`. Xem hóa đơn chưa trả, thông báo và lịch sử CASH đã ghi. Dừng trước thao tác thanh toán trực tuyến. Thử mở route admin để thấy guard yêu cầu đăng nhập. Kiểm thử API với quyền cư dân trả 403.
5. **8–10 phút**. Đối soát all-time theo API admin: tổng phải thu 15.600.000 đồng, đã thu CASH 2.800.000 đồng, còn 12.800.000 đồng. Hóa đơn hủy 3.600.000 đồng nằm ngoài tổng phải thu. Tắt launcher bằng Stop.

## Tạo lại có kiểm soát

`scripts/showcase/prepare-showcase-account.ps1` tạo schema nếu chưa có, chỉ tiếp tục nếu chưa có bảng. Script dùng Docker MySQL local đã cấu hình, cấp quyền riêng trên `bluemoon_showcase` và lưu mật khẩu mới bằng DPAPI. `scripts/showcase/init-showcase.ps1` khởi tạo Hibernate và admin qua profile bootstrap trên cổng 9066. SQL initialization và scheduler tắt. Chạy từ thư mục gốc với JAR backend đã đóng gói.

Từ repo root, chỉ trên phiên bootstrap đã xác minh, đặt `$env:BM_SHOWCASE_ACK='bluemoon_showcase'` rồi chạy `node scripts/showcase/seed-showcase.cjs`. Script chọn căn hộ trống do initializer tạo, gọi API để tạo hồ sơ/hộ/hóa đơn và ghi CASH. Nó dừng khi thấy dữ liệu hóa đơn hoặc tệp credentials đã có. Nếu bị gián đoạn, kiểm kê phần đã tạo trước khi tiếp tục. Giữ dữ liệu hiện hữu và không xóa volume/schema để chạy lại.

Trong khi bootstrap trên 9066, chạy `node scripts/showcase/seed-showcase-campaigns.cjs` để bổ sung danh mục và sáu đợt thu. Script kiểm tra PID listener, cổng và JDBC URL. Chạy lại hai script seed để kiểm tra dữ liệu đã có. Seed căn hộ/hộ/hóa đơn dừng nếu phát hiện bộ dữ liệu dở dang hoặc khác dự kiến. Seed đợt thu dùng mã cố định. Sau đó dừng bootstrap bằng Ctrl+C rồi chạy launcher để Hibernate validate.

Để kiểm thử từ đầu mà giữ showcase hiện tại, dùng `-Acceptance` cho hai script PowerShell, `--acceptance` cho hai script Node và đặt `$env:BM_SHOWCASE_ACK='bluemoonshowcaseacceptance'`. Chế độ này chỉ dùng schema `bluemoonshowcaseacceptance` và lưu credential mới tại `target/final-06/replay/`. Chạy seed trong terminal thứ hai khi bootstrap sẵn sàng. Quy trình tạo mật khẩu riêng trên máy người thao tác.

```powershell
# Terminal 1, từ repo root, sau khi Docker MySQL sẵn sàng
Push-Location Backend
.\mvnw.cmd -B -ntp -DskipTests package
Pop-Location
powershell.exe -NoProfile -File scripts/showcase/prepare-showcase-account.ps1 -Acceptance
powershell.exe -NoProfile -File scripts/showcase/init-showcase.ps1 -Acceptance
```

```powershell
# Terminal 2, từ repo root
$env:BM_SHOWCASE_ACK = 'bluemoonshowcaseacceptance'
node scripts/showcase/seed-showcase.cjs --acceptance
node scripts/showcase/seed-showcase-campaigns.cjs --acceptance
.\scripts\showcase\verify-acceptance.ps1
# Chạy lại hai lệnh seed và verify. Sau đó Ctrl+C tại Terminal 1.
```

Chạy bootstrap trong PowerShell con để biến DB của nó không ảnh hưởng lệnh Start hằng ngày. Nếu bootstrap bị ngắt, giữ tệp DPAPI và kiểm kê schema trước khi thử lại. `Get-DemoAccount.ps1 -Acceptance` dùng tài khoản của lượt nghiệm thu. Không provision dữ liệu xe riêng. Kịch bản phí xe xác minh danh mục phí đỗ ô tô, không phát sinh giao dịch SePay.

Nếu Start thất bại, chạy Status và kiểm tra Docker, JDK 17, lockfile frontend, schema trong env local và cổng 9090/3000. Không đổi DDL sang update khi chạy demo hằng ngày. TV5 xác nhận OTP qua Gmail thật hoạt động. Demo đối soát bằng CASH vì webhook SePay Sandbox vẫn trả 401. Xem [kết quả UAT](EXTERNAL_INTEGRATION_UAT.md). V1.0 có danh mục mức phí đỗ xe, chưa xác minh module quản lý 24 hồ sơ phương tiện độc lập.

Nếu MySQL báo `1044`, kiểm tra tên schema và tài khoản dùng cho phiên này. Launcher ưu tiên biến môi trường của phiên PowerShell so với `Backend/.env.local`. Lệnh dưới chỉ liệt kê tên biến trùng, giữ kín giá trị:

```powershell
Get-ChildItem Env:DB_URL, Env:DB_USERNAME, Env:DB_PASSWORD -ErrorAction SilentlyContinue |
    Select-Object -ExpandProperty Name
```

Nếu phiên hiện tại đang nạp cấu hình DB khác, mở PowerShell mới không nạp cấu hình cũ. Dùng `.\BlueMoon.ps1 Check -ExpectedSchema bluemoon_showcase` để xác nhận quyền trước khi `Start`. Tài khoản showcase chỉ cần quyền ở schema showcase. Khi login thất bại, xác minh Status báo `bluemoon_showcase` và dùng tên tài khoản kèm mật khẩu từ helper trong cùng phiên Windows.
