# Giao diện BlueMoon V1.0

BlueMoon phục vụ hai nhóm thao tác. Ban quản lý tra cứu căn hộ, cư dân và công nợ. Cư dân xem thông tin hộ, hóa đơn, thanh toán và thông báo. Giữ nhãn tiếng Việt và dùng những thao tác quen thuộc như bảng, bộ lọc, tab và hộp thoại xác nhận.

## Token Chakra UI

| Vai trò | Token | Cách dùng |
|---|---|---|
| Nền và bề mặt | `canvas`, `surface`, `hairline` | Nền trang, panel nội dung và đường phân cách |
| Văn bản | `ink`, `mutedInk` | Nội dung chính và thông tin phụ |
| Hành động | `brand`, `darkBrand`, `focusRing` | CTA, điều khiển bàn phím và lựa chọn |
| Hình dạng | `panel`, `control` | Bán kính panel 12 px, input và nút 8 px |
| Tương tác | `touchTarget` | Vùng tương tác tối thiểu 44 px cho nút biểu tượng chính |
| Kiểu chữ | `body`, `heading` | Segoe UI, system-ui, Noto Sans hoặc Arial có sẵn trên máy. Dấu tiếng Việt hoạt động khi ngoại tuyến |

Đặt giá trị màu theo chế độ sáng và tối trong `FrontEnd/src/theme/styles.js`. Trạng thái thanh toán dùng cả chữ và màu. Bảng dài giới hạn cuộn ngang trong vùng bảng để phần còn lại của trang giữ đúng viewport.

## Mẫu bố cục và phản hồi

- Admin và cư dân dùng chung header nằm trong luồng trang. Breadcrumb, tiêu đề và nhóm thao tác tự xếp dọc dưới `md`, rồi nằm cùng hàng trên màn hình rộng. Trang con cần khoảng cách theo nội dung, không bù chiều cao navbar.
- Dùng nút có tên truy cập, hiển thị viền focus và giữ menu thoại của Chakra. Bố cục hồ sơ dùng lưới một cột trên mobile và hai cột khi đủ rộng.
- Luồng xác thực dùng trạng thái đang gửi, ngăn gửi trùng và hiển thị thông báo 429 tiếng Việt. `Retry-After` được dùng khi đọc được, theo số giây hoặc ngày HTTP. OTP gửi hoặc gửi lại dùng mức chờ mặc định 300 giây theo cửa sổ backend. Các yêu cầu xác thực khác có mức chờ giao diện mặc định 30 giây. Backend tiếp tục quyết định hạn mức thực tế.
