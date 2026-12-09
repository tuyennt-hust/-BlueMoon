# Nhật ký quyết định và thống nhất — TV2

**Thành viên:** TV2 (Vũ)
**Nhánh hiện tại:** `feat/tv2/residence-transition`
**Cập nhật lần cuối:** 2026-12-07

Tài liệu này ghi lại những gì TV2 và trợ lý đã thống nhất, các quyết định nghiệp vụ do TV2 đưa ra, cùng các lưu ý phối hợp. Theo xác nhận của TV2 ngày 2026-12-05, TV1, TV3, TV4 và TV5 đã duyệt mô hình nghiệp vụ được phản ánh trong [`docs/ERD.md`](../../ERD.md). Các trạng thái “cần rà soát” ghi trong bảng quyết định bên dưới phản ánh thời điểm lập câu hỏi; xác nhận nhóm này thay thế trạng thái chờ duyệt nghiệp vụ. Chi tiết API, schema/migration và cách triển khai theo từng module vẫn phải phối hợp với owner tương ứng.

## 1. Đã thống nhất

| Mã | Nội dung | Ảnh hưởng tới | Trạng thái |
|---|---|---|---|
| A-01 | TV2 (Vũ) phụ trách căn hộ, cư dân và chủ trì ERD; nhánh ban đầu là `minhvu/resident`, sau đó dùng các nhánh công việc TV2 theo từng PR. | TV1–TV5 theo các phần giao nhau được ghi trong `docs/TEAM_ASSIGNMENT.md` và `docs/FILE_OWNERSHIP.md`. | Ghi nhận lịch sử; nhánh hiện tại xem ở đầu tài liệu. |
| A-02 | Bắt đầu bằng việc rà luồng đọc/ghi hiện có giữa `User`, `Resident` và `Apartment`; bước đầu chỉ phân tích mã, chưa sửa mã hoặc tự chốt ERD DRAFT. | TV1 (tài khoản), TV3 (phát sinh phí/hóa đơn), TV4 (dữ liệu thanh toán), TV5 (ERD/tích hợp/kiểm thử). | Đã thực hiện phân tích tĩnh. |
| A-03 | Khi TV2 đưa ra quyết định có ảnh hưởng tới người khác hoặc module khác, trợ lý phải chỉ rõ ai bị ảnh hưởng và nội dung cần phối hợp. | Các thành viên liên quan theo quyết định cụ thể; không mặc định một quyết định TV2 có thể tự chốt thay họ. | Đã thống nhất theo yêu cầu của TV2. |
| A-04 | Không tự quyết nội dung ERD/API đang DRAFT; không sửa mã nguồn, commit hoặc push nếu TV2 chưa yêu cầu rõ. | TV1–TV5; đặc biệt người quản lý file `SHARED` và consumer của API/ERD. | Đang áp dụng. |
| A-05 | Gom 3–4 câu hỏi liên quan trong một lượt để TV2 trả lời cùng lúc; với quyết định ảnh hưởng người khác, nêu rõ người/module bị ảnh hưởng. | TV2 và các thành viên/module liên quan theo từng câu hỏi. | Đã thống nhất theo yêu cầu mới nhất của TV2. |
| A-06 | Đây là project môn học; ưu tiên giải pháp đơn giản, hợp lý, vừa đủ yêu cầu và dễ triển khai. Mỗi câu hỏi phải kèm phương án đề xuất và lý do ngắn; nêu rõ thành viên/module bị ảnh hưởng. | TV2 và các thành viên/module liên quan theo từng quyết định; tránh mở rộng phạm vi không cần thiết. | Đã thống nhất theo yêu cầu của TV2. |

## 2. Phương án nghiệp vụ TV2 đã đồng ý

| Mã | Phương án | Ảnh hưởng tới | Trạng thái |
|---|---|---|---|
| D-01 | Một căn hộ có thể có nhiều cư dân sinh sống; mỗi cư dân có một căn hộ cư trú hiện tại tại một thời điểm; lưu lịch sử chuyển đến/chuyển đi để giữ dữ liệu cư trú cũ. | **TV1:** liên kết tài khoản, quyền và trạng thái khi cư dân chuyển đi. **TV3:** xác định căn hộ/hộ và thời điểm dùng khi lập hóa đơn. **TV4:** tham chiếu hóa đơn/giao dịch cũ khi cư dân chuyển đi. **TV5:** cập nhật ERD, API contract và ca kiểm thử. **TV2:** chủ trì mô hình cư trú và quy tắc lịch sử. | TV2 đã đồng ý phương án; cần TV1, TV3–TV5 rà soát/duyệt phần ảnh hưởng trước khi chốt ERD. ERD vẫn **DRAFT**. |
| D-02 | Mỗi lần cư trú có ngày bắt đầu; lần cư trú hiện tại chưa có ngày kết thúc. Khi cư dân chuyển đi, ghi ngày kết thúc cho lần cư trú cũ và tạo lần cư trú mới. Một cư dân chỉ có một lần cư trú hiện tại tại một thời điểm. | **TV1:** quyền và trạng thái truy cập sau khi chuyển căn. **TV3–TV4:** giữ liên kết hóa đơn/giao dịch cũ với đúng căn và thời kỳ. **TV5:** ERD, API và kiểm thử chuyển căn. **TV2:** quy tắc lịch sử cư trú. | TV2 đã đồng ý phương án; cách lưu ngày được ghi tại D-11, quy tắc tự kết thúc khi chuyển căn tại D-16. TV1, TV3–TV5 cần rà soát trước khi chốt ERD. |
| D-03 | Mỗi căn hộ chỉ có một hộ gia đình cư trú tại một thời điểm. Hộ có một chủ hộ và các thành viên; cư dân cùng sinh sống trong căn hộ thuộc hộ đó. Hộ có thể thay đổi theo thời gian khi cư dân chuyển đi/chuyển đến. | **TV1:** quyền tài khoản, hồ sơ và vai trò chủ hộ/thành viên. **TV3:** xác nhận đơn vị lập hóa đơn và người đại diện hộ. **TV5:** ERD, API và kiểm thử hộ/cư dân. **TV2:** mô hình hộ và lịch sử cư trú. | TV2 đã xác nhận hướng nghiệp vụ; cần TV1, TV3, TV5 rà soát trước khi chốt ERD. TV4 rà soát nếu việc gắn hóa đơn/giao dịch theo hộ bị ảnh hưởng. ERD vẫn **DRAFT**. |
| D-04 | Trong phạm vi hiện tại, chỉ quản lý cư dân đang sống tại căn hộ; chưa quản lý chủ sở hữu căn hộ như một vai trò/quan hệ riêng. | **TV1:** phạm vi hồ sơ và liên kết tài khoản. **TV3:** xác nhận khoản thu hiện theo căn hộ/hộ/cư dân, không theo chủ sở hữu. **TV5:** phạm vi ERD/API và tài liệu. TV4 rà nếu contract thanh toán dùng thông tin chủ sở hữu. | TV2 đã chọn phương án; cần TV1, TV3, TV5 rà soát phạm vi liên module. Quản lý chủ sở hữu nằm ngoài phạm vi hiện tại; ERD vẫn **DRAFT**. |
| D-05 | Hóa đơn lịch sử cần gắn với cư dân sinh sống trong thời kỳ phát sinh; khi cư dân mới chuyển vào, hóa đơn cũ không tự chuyển sang họ. | **TV1:** quyền xem hóa đơn theo lịch sử cư trú. **TV3:** mô hình hóa đơn và phạm vi áp dụng. **TV4:** thanh toán/giao dịch giữ đúng hóa đơn và thời kỳ. **TV5:** ERD, API và kiểm thử. **TV2:** liên kết lịch sử cư trú với hộ/cư dân. | TV2 xác nhận hướng nghiệp vụ; cần TV1, TV3–TV5 rà soát cách biểu diễn. Quyền của đại diện mới/cũ với hóa đơn được ghi tại D-06–D-10; ERD vẫn **DRAFT**. |
| D-06 | Chỉ đại diện hộ được xem hóa đơn của hộ trong thời kỳ cư trú tương ứng. | **TV1:** phân quyền xem hóa đơn theo tài khoản đại diện hộ. **TV3:** xác định chủ thể/hộ trên hóa đơn. **TV4:** kiểm tra quyền trong luồng thanh toán nếu cần. **TV5:** API và ca kiểm thử quyền. **TV2:** quan hệ đại diện hộ và lịch sử cư trú. | TV2 đã chọn quy tắc xem; D-07 chọn quyền thanh toán. Cần TV1, TV3–TV5 rà soát trước khi chốt API/ERD. |
| D-07 | Chỉ đại diện hộ được xem và thanh toán hóa đơn của hộ. | **TV1:** phân quyền tài khoản đại diện. **TV3:** gắn hóa đơn với hộ và quy tắc thanh toán. **TV4:** bảo vệ luồng thanh toán, xác định người trả và giao dịch. **TV5:** API và ca kiểm thử quyền. **TV2:** xác định đại diện hộ theo thời kỳ. | TV2 đã chọn phương án A; cần TV1, TV3–TV5 rà soát trước khi chốt ERD/API. Việc đổi đại diện và quyền theo hóa đơn cũ được ghi tại D-08–D-10. |
| D-08 | Đại diện mới không được xem hoặc thanh toán hóa đơn phát sinh trong thời kỳ đại diện cũ. | **TV1:** quyền xem theo thời kỳ đại diện. **TV3:** giữ hóa đơn gắn với kỳ/hộ phát sinh. **TV4:** xác định người có quyền thanh toán hóa đơn chưa trả. **TV5:** API và ca kiểm thử đổi đại diện. **TV2:** lịch sử đại diện hộ. | TV2 đã chọn phương án; cần TV1, TV3–TV5 rà soát trước khi chốt ERD/API. Quyền của đại diện cũ đối với hóa đơn chưa trả được ghi tại D-09. |
| D-09 | Đại diện cũ giữ quyền xem và thanh toán các hóa đơn chưa trả phát sinh trong thời kỳ mình đại diện cho đến khi các hóa đơn đó được hoàn tất. | **TV1:** giữ/thu hồi quyền tài khoản đúng phạm vi. **TV3:** trạng thái hoàn tất của hóa đơn. **TV4:** xác nhận thanh toán và đóng quyền sau khi hoàn tất. **TV5:** API, nhật ký và ca kiểm thử đổi đại diện. **TV2:** lịch sử đại diện theo thời kỳ. | TV2 đã chọn phương án; cần TV1, TV3–TV5 rà soát trước khi chốt. Sau khi hóa đơn hoàn tất, quyền xem của đại diện cũ được quy định tại D-10. |
| D-10 | Sau khi hóa đơn được thanh toán hoàn tất, đại diện cũ không cần tiếp tục xem hóa đơn đó. Bản ghi hóa đơn và giao dịch vẫn được lưu trong hệ thống; quyết định này chỉ giới hạn quyền xem của đại diện cũ. | **TV1:** thời điểm thu hồi quyền xem của tài khoản cũ. **TV3:** trạng thái hóa đơn hoàn tất. **TV4:** xác nhận giao dịch/thanh toán hoàn tất. **TV5:** API và kiểm thử quyền. **TV2:** lịch sử đại diện hộ. | TV2 đã chọn phương án; cần TV1, TV3–TV5 rà soát cách triển khai quyền. Không xóa dữ liệu hóa đơn/giao dịch. |
| D-11 | Thời điểm bắt đầu và kết thúc cư trú chỉ lưu ngày, không lưu giờ. | **TV1:** thời điểm hiệu lực quyền cư dân. **TV3–TV4:** đối chiếu kỳ hóa đơn/giao dịch với lịch sử cư trú. **TV5:** kiểu dữ liệu ERD/API và ca kiểm thử. **TV2:** quy tắc thời gian cư trú. | TV2 đã chọn độ chính xác theo ngày; cần TV1, TV3–TV5 rà soát trước khi chốt ERD/API. |
| D-12 | Tạm vắng chỉ đổi trạng thái, không kết thúc lần cư trú; chuyển đi mới ghi ngày kết thúc cư trú. | **TV1:** quyền truy cập của cư dân tạm vắng. **TV3:** xác nhận ảnh hưởng của tạm vắng tới khoản thu. **TV5:** ERD, API và ca kiểm thử trạng thái cư trú. **TV2:** lịch sử cư trú. | TV2 đã đồng ý hướng này; cần TV1, TV3, TV5 rà soát. Quy tắc tính phí khi tạm vắng do TV3 xác nhận; ERD vẫn **DRAFT**. |
| D-13 | Cư trú tạm thời không bắt buộc có ngày hết hạn; ghi nhận bằng trạng thái tạm trú. | **TV1:** cách trạng thái cư trú thể hiện trên tài khoản/quyền. **TV3:** xác nhận trạng thái có ảnh hưởng khoản thu hay không. **TV5:** ERD/API và ca kiểm thử trạng thái. **TV2:** theo dõi hồ sơ cư trú. | TV2 đã chọn phương án; cần TV1, TV3, TV5 rà soát trước khi chốt. Không tự động kết thúc cư trú chỉ vì thiếu ngày hết hạn. |
| D-14 | Cho phép nhập trước ngày bắt đầu cư trú trong tương lai để ghi nhận kế hoạch chuyển đến; quan hệ cư trú chỉ có hiệu lực từ đúng ngày bắt đầu đã nhập. | **TV1:** thời điểm bắt đầu quyền truy cập cư dân. **TV3–TV4:** thời điểm áp dụng hóa đơn/giao dịch. **TV5:** API, trạng thái hiệu lực và ca kiểm thử. **TV2:** lịch sử cư trú theo ngày. | TV2 đã chọn phương án; cần TV1, TV3–TV5 rà soát thời điểm hiệu lực trước khi chốt ERD/API. |
| D-15 | Cho phép nhập ngày cư trú trong quá khứ để ghi nhận sự việc đã xảy ra nhưng được cập nhật vào hệ thống sau đó. | **TV1:** quyền truy cập tính theo ngày hiệu lực đã ghi. **TV3–TV4:** phân bổ hóa đơn/giao dịch theo thời kỳ cư trú. **TV5:** API và kiểm tra dữ liệu lịch sử. **TV2:** nhập/cập nhật lịch sử cư trú. | TV2 đã chọn cho phép ngày quá khứ; cần TV1, TV3–TV5 rà soát quyền chỉnh sửa và ảnh hưởng dữ liệu nghiệp vụ. |
| D-16 | Khi nhập ngày bắt đầu cư trú tại căn hộ mới, hệ thống tự kết thúc lần cư trú hiện tại ở căn hộ cũ vào ngày liền trước. | **TV1:** thời điểm đổi quyền giữa hai căn hộ. **TV3–TV4:** phân bổ hóa đơn/giao dịch theo ngày kết thúc và bắt đầu. **TV5:** quy tắc tự động cập nhật, API và ca kiểm thử. **TV2:** lịch sử cư trú và chuyển căn. | TV2 đã chọn tự động kết thúc lần cư trú cũ vào ngày trước ngày bắt đầu mới; cần TV1, TV3–TV5 rà soát trước khi chốt. |
| D-17 | Dùng `Apartment.id` làm khóa liên kết ổn định tới căn hộ; `apartmentNumber` là mã hiển thị có thể thay đổi. | **TV1:** liên kết tài khoản với căn hộ. **TV3–TV4:** tham chiếu hóa đơn/giao dịch khi đổi số căn. **TV5:** ERD/API và chuyển đổi dữ liệu cũ. **TV2:** liên kết lịch sử cư trú. | TV2 chọn phương án A; cần TV1, TV3–TV5 rà soát, nhất là cách giữ tham chiếu hóa đơn hiện đang dùng số căn hộ. |
| D-18 | Khi một gia đình rời căn hộ và gia đình khác chuyển vào, tạo hồ sơ hộ mới; giữ hồ sơ hộ cũ và lịch sử/hóa đơn thuộc thời kỳ cũ. | **TV1:** quyền đại diện và thành viên theo hộ/thời kỳ. **TV2:** lịch sử hộ/cư trú. **TV3–TV4:** giữ hóa đơn và thanh toán cũ đúng hộ. **TV5:** ERD/API, migration và kiểm thử. | TV2 chọn phương án A; cần TV1, TV3–TV5 rà soát cấu trúc và liên kết lịch sử trước khi chốt. |
| D-19 | Chỉ ban quản lý/admin được ghi hoặc sửa ngày cư trú, kể cả ngày quá khứ. | **TV1:** phân quyền API quản lý cư trú. **TV5:** API, kiểm thử quyền và nhật ký thay đổi. **TV2:** quy trình cập nhật hồ sơ. | TV2 chọn phương án A; cần TV1 và TV5 rà soát quyền admin và cách ghi nhận thay đổi trước khi triển khai. |
| D-20 | Đại diện hộ đồng thời là chủ hộ. | **TV1:** role/quyền tài khoản. **TV2:** dữ liệu chủ hộ và thành viên. **TV3:** người đại diện trên hóa đơn. **TV5:** ERD/API và kiểm thử. | TV2 đã xác nhận; cần TV1, TV3, TV5 rà soát tính nhất quán với mô hình role và hóa đơn. |
| D-21 | Thành viên hộ có thể gửi yêu cầu thay đổi đại diện; admin phê duyệt yêu cầu trước khi thay đổi có hiệu lực. | **TV1:** quyền yêu cầu/phê duyệt và cập nhật tài khoản. **TV2:** quy trình thay đổi chủ hộ/đại diện. **TV5:** API, trạng thái yêu cầu và kiểm thử. | TV2 đã chọn phương án B; cần TV1, TV5 rà soát luồng yêu cầu/phê duyệt và TV3–TV4 rà soát quyền hóa đơn trong lúc chờ duyệt. |
| D-22 | Mỗi hộ đang có người cư trú phải có đúng một đại diện đang hoạt động tại mọi thời điểm. | **TV1:** bảo đảm tài khoản đại diện có quyền hợp lệ. **TV2:** trạng thái hộ/đại diện. **TV3–TV4:** quyền xem và thanh toán hóa đơn không bị trống hoặc trùng. **TV5:** ràng buộc ERD/API và ca kiểm thử. | TV2 đã xác nhận; cần TV1, TV3–TV5 rà soát xử lý lúc tạo hộ, đổi đại diện và khi tài khoản bị vô hiệu hóa. |
| D-23 | Yêu cầu thay đổi chủ hộ/đại diện do chính thành viên muốn nhận vai trò chủ hộ mới gửi. | **TV1:** quyền gửi yêu cầu bằng tài khoản. **TV2:** kiểm tra người gửi thuộc hộ. **TV5:** API và kiểm thử yêu cầu đổi chủ hộ. | TV2 đã chọn; cần TV1, TV2, TV5 rà soát quyền gửi và cách xác minh thành viên. |
| D-24 | Chủ hộ/đại diện mới có hiệu lực ngay khi admin duyệt yêu cầu. | **TV1:** thời điểm đổi quyền tài khoản. **TV3–TV4:** quyền xem/thanh toán theo thời kỳ đại diện. **TV5:** trạng thái và thời điểm hiệu lực trên API. | TV2 đã chọn; cần TV1, TV3–TV5 rà soát để đồng bộ với quyền của đại diện cũ theo D-08–D-10. |
| D-25 | Không được vô hiệu hóa hoặc xóa tài khoản đại diện hiện tại trước khi đã chỉ định đại diện thay thế. | **TV1:** quy trình vô hiệu hóa/xóa tài khoản và API admin. **TV2:** bảo đảm hộ luôn có chủ hộ/đại diện. **TV3–TV4:** tránh hộ mất người xử lý hóa đơn. **TV5:** kiểm thử ràng buộc. | TV2 đã chọn; cần TV1, TV3–TV5 rà soát hành vi khi xóa/vô hiệu hóa và quy trình chỉ định thay thế. |
| D-26 | Mọi cư dân là thành viên hộ đều phải có tài khoản; chỉ chủ hộ/đại diện được xem và thanh toán hóa đơn. | **TV1:** tạo/liên kết tài khoản và phân quyền. **TV2:** bảo đảm mỗi thành viên cư trú gắn với tài khoản. **TV3–TV4:** chỉ chủ hộ được xem/thanh toán. **TV5:** ERD/API và kiểm thử quyền. | TV2 đã chọn phương án A; cần TV1, TV3–TV5 rà soát liên kết tài khoản và quyền hóa đơn. |
| D-27 | Người gửi yêu cầu làm chủ hộ mới phải là thành viên đang cư trú trong chính hộ đó. | **TV1:** xác thực tài khoản người yêu cầu. **TV2:** kiểm tra membership hiện tại. **TV5:** validation/API và ca kiểm thử. | TV2 đã chọn phương án A; cần TV1, TV2, TV5 rà soát xác nhận tư cách thành viên tại thời điểm gửi yêu cầu. |
| D-28 | Khi một thành viên chuyển đi nhưng các thành viên khác vẫn cư trú, giữ nguyên hồ sơ hộ và chỉ kết thúc lần cư trú của thành viên chuyển đi. Nếu người chuyển đi là chủ hộ, admin phải duyệt đổi chủ hộ trước. | **TV1:** quyền tài khoản thành viên/chủ hộ khi chuyển đi. **TV2:** lịch sử thành viên và hộ. **TV3–TV4:** hóa đơn cũ vẫn gắn đúng hộ/thời kỳ. **TV5:** ERD/API và kiểm thử cập nhật thành viên. | TV2 đã chọn; cần TV1, TV3–TV5 rà soát luồng kết thúc cư trú và đổi chủ hộ. |
| D-29 | Khi cư dân rời BlueMoon và không chuyển đến căn hộ khác trong hệ thống, vô hiệu hóa tài khoản nhưng giữ hồ sơ cư dân và lịch sử cư trú. Nếu chuyển sang căn hộ khác trong BlueMoon, áp dụng luồng chuyển căn D-14–D-16. | **TV1:** quy trình vô hiệu hóa và không xóa hồ sơ. **TV2:** giữ lịch sử cư trú. **TV3–TV4:** bảo toàn hóa đơn/giao dịch cũ. **TV5:** API, liên kết dữ liệu và kiểm thử. | TV2 đã chọn phương án B; cách xử lý tài khoản đại diện có hóa đơn chưa trả cần chốt theo P-09 để không xung đột D-09. |
| D-30 | Khi thành viên cuối cùng rời căn hộ, chuyển hộ sang ngừng hoạt động nhưng giữ hồ sơ, lịch sử thành viên và hóa đơn/giao dịch cũ. | **TV1:** trạng thái tài khoản thành viên. **TV2:** vòng đời hồ sơ hộ. **TV3–TV4:** bảo toàn hóa đơn/giao dịch lịch sử. **TV5:** trạng thái ERD/API và ca kiểm thử. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát thời điểm đổi trạng thái và tham chiếu lịch sử. |
| D-31 | Nếu đại diện cũ rời BlueMoon nhưng còn hóa đơn chưa trả của thời kỳ mình đại diện, giữ tài khoản đăng nhập với quyền giới hạn chỉ xem/thanh toán các hóa đơn đó; sau khi hoàn tất, thu hồi quyền xem các hóa đơn đã thanh toán và vô hiệu hóa tài khoản. | **TV1:** quyền giới hạn và thời điểm vô hiệu hóa. **TV2:** lịch sử đại diện/cư trú. **TV3:** trạng thái hóa đơn. **TV4:** xác nhận thanh toán hoàn tất. **TV5:** API và kiểm thử luồng ngoại lệ. | Vinh, Thành và Phúc đã thống nhất phương án trong lần phối hợp này; đang triển khai trên PR #3. TV5 cần rà endpoint/contract; kiểm thử payment cần API xử lý thanh toán của TV4. |
| D-32 | Khi tạo hộ mới, admin chỉ định một thành viên đang cư trú làm chủ hộ/đại diện ngay lúc tạo. | **TV1:** liên kết tài khoản thành viên với vai trò đại diện. **TV2:** quy trình tạo hộ. **TV5:** ERD/API và kiểm thử ràng buộc một đại diện. | TV2 đã đồng ý; cần TV1, TV5 rà soát luồng tạo hộ và điều kiện tài khoản hợp lệ. |
| D-33 | Admin ghi nhận thành viên mới vào hộ và cập nhật ngày cư trú; thành viên không tự thêm mình vào hộ. | **TV1:** xác thực tài khoản cư dân đã đăng ký. **TV2:** thành viên và lịch sử cư trú. **TV5:** API quản trị và kiểm thử quyền. | TV2 chọn phương án A; cần TV1, TV5 rà soát điểm liên kết tài khoản và quyền admin. |
| D-34 | Thành viên mới tự đăng ký và xác minh email bằng OTP; sau đó admin liên kết cư dân/tài khoản với hộ. | **TV1:** giữ luồng đăng ký, OTP và tạo tài khoản. **TV2:** liên kết cư dân vào hộ sau đăng ký. **TV5:** API/luồng tích hợp và kiểm thử. | TV2 đã chọn; cần TV1, TV5 rà soát thứ tự đăng ký–xác minh–liên kết và cách admin tìm đúng tài khoản. |
| D-35 | Đại diện hộ được xem danh sách thành viên và thông tin cơ bản của họ, nhưng không được sửa hồ sơ thành viên. | **TV1:** phân quyền đọc hồ sơ và giới hạn cập nhật. **TV2:** xác định dữ liệu thành viên hiển thị. **TV5:** response API và kiểm thử quyền. TV3 phối hợp nếu trường dữ liệu liên quan lập hóa đơn. | TV2 chọn phương án B; cần chốt danh sách trường “thông tin cơ bản” với TV1 và TV5 trước khi đưa vào API. |
| D-36 | Đại diện hộ được xem tên, vai trò trong hộ và trạng thái cư trú của các thành viên; không được xem email/số điện thoại theo quyết định hiện tại. | **TV1:** giới hạn trường response và quyền dữ liệu cá nhân. **TV2:** thông tin hộ hiển thị. **TV5:** DTO/API và kiểm thử. | TV2 đã chọn phương án B; cần TV1, TV5 rà soát các trường hiển thị trước khi chốt API. |
| D-37 | Mỗi thành viên được tự sửa tên và số điện thoại của chính mình; admin tiếp tục quản lý liên kết hộ/căn hộ và ngày cư trú. | **TV1:** API hồ sơ và xác thực chủ thể. **TV2:** giữ quyền quản lý quan hệ cư trú/hộ. **TV5:** phân quyền và kiểm thử. | TV2 đã đồng ý; cần TV1, TV5 rà soát trường tự sửa được và cách cập nhật liên hệ. |
| D-38 | Tài khoản mới chỉ hoạt động sau khi OTP đã xác minh và admin liên kết cư dân/tài khoản với hộ; trước đó chưa được truy cập các chức năng cư dân. | **TV1:** trạng thái đăng ký/kích hoạt và quyền đăng nhập. **TV2:** liên kết tài khoản với hộ. **TV5:** luồng API và kiểm thử trạng thái chờ liên kết. | TV2 đã chọn phương án; cần TV1, TV5 rà soát cách lưu tài khoản đã xác minh nhưng chưa liên kết và cách admin xử lý. |
| D-39 | Thay đổi tên và số điện thoại do thành viên tự cập nhật có hiệu lực ngay, không chờ admin duyệt. | **TV1:** cập nhật hồ sơ và xác thực người sửa. **TV2:** thông tin thành viên hiển thị trong hộ. **TV5:** API và kiểm thử cập nhật ngay. | TV2 đã chọn phương án; cần TV1, TV5 rà soát đồng bộ dữ liệu hồ sơ cá nhân và dữ liệu cư dân. |
| D-40 | Tách **loại cư trú** (`THUONGTRU`/`TAMTRU`) khỏi **tình trạng hiện diện** (đang cư trú/tạm vắng), để hai thông tin có thể cùng được ghi nhận. | **TV1:** quyền/trạng thái cư dân. **TV2:** dữ liệu cư trú. **TV3:** tính phí khi tạm vắng. **TV5:** thay đổi entity/enum, ERD, API và test. | TV2 đồng ý hướng này; cần TV1, TV3, TV5 rà soát vì khác với enum đơn `ResidentStatus` hiện tại. Chưa sửa schema/mã. |
| D-41 | Chủ hộ/đại diện tạm vắng nhưng chưa chuyển đi vẫn giữ vai trò đại diện và quyền xem/thanh toán hóa đơn. | **TV1:** quyền tài khoản khi tạm vắng. **TV3–TV4:** quyền và xử lý hóa đơn/thanh toán. **TV5:** API/kiểm thử trạng thái. **TV2:** vai trò hộ. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát trước khi chốt. Tạm vắng có ảnh hưởng tới số tiền/khoản thu cần TV3 xác nhận riêng. |
| D-42 | Lần cư trú mới mặc định ở trạng thái đang cư trú khi ngày bắt đầu có hiệu lực; admin đổi sang tạm vắng khi cần. | **TV1:** quyền/trạng thái cư dân. **TV2:** khởi tạo lịch sử cư trú. **TV3:** khoản thu khi tạm vắng. **TV5:** mặc định dữ liệu và test. | TV2 đã đồng ý; cần TV1, TV3, TV5 rà soát trước khi chốt. |
| D-43 | Chỉ admin thay đổi loại cư trú (`THUONGTRU`/`TAMTRU`) và trạng thái hiện diện (đang cư trú/tạm vắng). | **TV1:** phân quyền cập nhật dữ liệu. **TV2:** quản lý thông tin cư trú. **TV3:** ảnh hưởng phí khi thay đổi trạng thái. **TV5:** API và kiểm thử quyền. | TV2 đã đồng ý; cần TV1, TV3, TV5 rà soát quyền cập nhật. |
| D-44 | Khi cả gia đình chuyển sang căn hộ khác, tạo hồ sơ hộ mới gắn với căn hộ mới; hồ sơ hộ cũ ngừng hoạt động nhưng vẫn giữ lịch sử và hóa đơn. | **TV1:** liên kết tài khoản của các thành viên sang hộ mới. **TV2:** lịch sử hộ/căn. **TV3–TV4:** hóa đơn cũ thuộc hộ cũ. **TV5:** ERD/API và kiểm thử chuyển hộ. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát tính nhất quán với quyền và hóa đơn lịch sử. |
| D-45 | Khi một thành viên chuyển riêng sang căn hộ khác, tạo hồ sơ hộ mới tại căn mới cho thành viên đó; hộ cũ giữ các thành viên còn lại. Nếu căn cũ không còn cư dân, hộ cũ ngừng hoạt động nhưng vẫn được lưu. | **TV1:** cập nhật liên kết tài khoản và quyền cư dân. **TV2:** lịch sử membership/hộ. **TV3–TV4:** giữ hóa đơn cũ đúng hộ/thời kỳ. **TV5:** ERD/API và kiểm thử. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát. Khi tạo hộ mới, áp dụng quy tắc admin chỉ định chủ hộ tại D-32. |
| D-46 | Hóa đơn gắn với hồ sơ hộ đang cư trú tại căn hộ trong kỳ phát sinh; gia đình mới không nhận hóa đơn của hộ trước. | **TV1:** quyền xem theo hộ/thời kỳ. **TV2:** liên kết hộ với căn hộ và lịch sử cư trú. **TV3:** entity/phạm vi bill. **TV4:** giao dịch giữ đúng hóa đơn. **TV5:** ERD/API/test. | TV2 đồng ý hướng này; cần TV3 duyệt vì sở hữu module hóa đơn, TV1/TV4/TV5 rà soát liên kết và quyền. |
| D-47 | Tạm vắng không tự động làm giảm hoặc ngừng khoản phí; trạng thái tạm vắng chỉ phản ánh tình trạng cư trú. | **TV2:** loại/trạng thái cư trú. **TV3:** quy tắc tính phí. **TV4:** số tiền thanh toán. **TV5:** kiểm thử. | TV2 đồng ý đề xuất đơn giản; đây là nghiệp vụ của TV3 nên cần TV3 xác nhận trước khi chốt. |
| D-48 | Mỗi cư dân có đúng một tài khoản; mỗi tài khoản liên kết với tối đa một hồ sơ cư dân (quan hệ 1:1). | **TV1:** tạo và liên kết tài khoản. **TV2:** định danh cư dân. **TV5:** ERD/API và ràng buộc dữ liệu. | TV2 đã đồng ý; cần TV1, TV5 rà soát dữ liệu hiện có và tính duy nhất của liên kết. |
| D-49 | Vai trò chủ hộ/thành viên thuộc về quan hệ hộ, tách khỏi role đăng nhập `RESIDENT`; đổi chủ hộ không đổi role tài khoản. | **TV1:** phân quyền tài khoản và quyền hộ. **TV2:** role của thành viên theo hộ. **TV3–TV4:** quyền hóa đơn/thanh toán theo chủ hộ. **TV5:** ERD/API và kiểm thử. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát cách cấp quyền hóa đơn dựa trên vai trò hộ. |
| D-50 | Loại cư trú và trạng thái hiện diện được lưu trên từng lần cư trú, thay vì trên hồ sơ cư dân chung. | **TV1:** quyền theo lần cư trú. **TV2:** thông tin lịch sử cư trú. **TV3:** khoản thu. **TV5:** cấu trúc ERD/API và test. | TV2 đã đồng ý; cần TV1, TV3, TV5 rà soát trước khi chốt schema. |
| D-51 | Chỉ lưu trạng thái hiện tại đang cư trú/tạm vắng trên lần cư trú; không tạo bảng/lịch sử riêng cho mỗi giai đoạn tạm vắng. | **TV2:** trạng thái hiện tại. **TV3:** phí khi tạm vắng. **TV5:** giảm độ phức tạp ERD/API/test. | TV2 đã đồng ý theo hướng tối giản; cần TV3 xác nhận phí và TV5 rà soát contract. |
| D-52 | Nếu căn hộ đích đã có hộ hoạt động, thêm cư dân chuyển đến vào hộ hiện hữu; không tạo hộ hoạt động thứ hai cho cùng căn hộ. | **TV1:** liên kết tài khoản/quyền. **TV2:** danh sách thành viên. **TV3–TV4:** hóa đơn theo hộ. **TV5:** ràng buộc ERD/API. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát. |
| D-53 | Nếu căn hộ đích đang trống hoặc chỉ có hộ đã ngừng hoạt động, tạo hộ mới; không khôi phục hồ sơ hộ cũ. | **TV2:** lịch sử hộ. **TV3–TV4:** giữ hóa đơn cũ thuộc hộ cũ. **TV5:** ERD/API. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát quyền và liên kết. |
| D-54 | Khi thêm thành viên vào hộ đang hoạt động, chủ hộ hiện tại giữ vai trò; người mới chỉ trở thành chủ hộ sau khi gửi yêu cầu và admin phê duyệt. | **TV1:** quyền tài khoản. **TV2:** vai trò thành viên. **TV3–TV4:** quyền hóa đơn/thanh toán. **TV5:** luồng yêu cầu và kiểm thử. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát trước khi chốt. |
| D-55 | Ngày bắt đầu cư trú là ngày đầu tiên cư trú; ngày kết thúc là ngày cuối cùng. Khi chuyển căn, lần cư trú cũ kết thúc vào ngày trước ngày bắt đầu tại căn mới. | **TV1:** thời điểm đổi quyền. **TV3–TV4:** phân bổ hóa đơn/giao dịch theo ngày. **TV5:** validation và ca kiểm thử. **TV2:** lịch sử cư trú. | TV2 đồng ý đề xuất; cần TV1, TV3–TV5 rà soát quy ước ngày trước khi chốt ERD/API. |
| D-56 | Nếu lịch chuyển đến tương lai bị hủy trước ngày hiệu lực, admin hủy lịch đó và lần cư trú hiện tại tiếp tục; không kết thúc lần cư trú cũ. | **TV1:** quyền cư dân. **TV2:** lịch sử cư trú. **TV3:** thời điểm phát sinh phí. **TV5:** API và kiểm thử hủy lịch. | TV2 đồng ý đề xuất; cần TV1, TV3, TV5 rà soát hành vi hủy lịch. |
| D-57 | Dùng hồ sơ hộ đang hoạt động làm căn cứ xác định cư dân hiện tại; giữ `ApartmentStatus` và logic liên quan như hiện tại cho tới khi TV3 xác nhận ý nghĩa/ảnh hưởng của `RENT`. | **TV2:** truy vấn hộ hiện tại. **TV3:** nghiệp vụ phí thuê. **TV5:** tích hợp trạng thái/API. | TV2 đồng ý cách tiếp cận; không tự đổi enum/logic phí. TV3 cần xác nhận ý nghĩa của `RENT`. |
| D-58 | Mỗi hồ sơ hộ là một giai đoạn cư trú tại một căn hộ, có ID riêng, liên kết `Apartment.id`, ngày bắt đầu/kết thúc; trạng thái hoạt động được suy ra từ ngày, không cần cột trạng thái riêng. Một căn hộ có nhiều hộ lịch sử nhưng tối đa một hộ hiện tại. | **TV1:** liên kết tài khoản. **TV2:** lịch sử hộ/căn hộ. **TV3–TV4:** hóa đơn/thanh toán lịch sử. **TV5:** ERD/API và ràng buộc dữ liệu. | TV2 đã đồng ý cấu trúc đề xuất; cần TV1, TV3–TV5 rà soát trước khi sửa ERD chính thức. |
| D-59 | Lưu cư dân–hộ bằng bản ghi thành viên riêng, gồm quan hệ với `Resident` và `Household`, ngày bắt đầu/kết thúc, loại cư trú, trạng thái hiện diện và vai trò trong hộ. | **TV1:** quyền theo quan hệ cư trú. **TV2:** lịch sử membership. **TV3:** dữ liệu liên quan phí. **TV5:** entity/ERD/API/test. | TV2 đã đồng ý cấu trúc đề xuất; cần TV1, TV3, TV5 rà soát trường và ràng buộc trước khi sửa schema. |
| D-60 | Mỗi hóa đơn liên kết với hồ sơ hộ của kỳ phát sinh và lưu đại diện hộ tại thời điểm phát hành để xác định quyền xử lý hóa đơn cũ. | **TV1:** quyền xem theo người đại diện được lưu. **TV2:** liên kết hộ theo giai đoạn. **TV3:** entity Bill. **TV4:** giao dịch/quyền thanh toán. **TV5:** ERD/API/test. | Thành và Phúc đã thống nhất cách nối hóa đơn; PR #3 bổ sung `householdId` và `representativeResidentIdAtIssue`. Không backfill hóa đơn cũ khi thiếu căn cứ; TV1/TV5 cần rà quyền và contract. |
| D-61 | Ngày bắt đầu hồ sơ hộ là ngày thành viên đầu tiên có lần cư trú hiệu lực tại căn hộ; nếu được lên lịch tương lai thì hộ chỉ hoạt động từ ngày đó. | **TV1:** thời điểm có quyền hộ. **TV2:** vòng đời hồ sơ hộ. **TV5:** trạng thái và kiểm thử. | TV2 đã đồng ý; cần TV1, TV5 rà soát. |
| D-62 | Khi thành viên cuối cùng rời đi, đặt ngày kết thúc hộ bằng ngày kết thúc cư trú của thành viên cuối và tự chuyển hộ sang ngừng hoạt động. | **TV2:** vòng đời hộ. **TV3–TV4:** giữ hóa đơn cũ. **TV5:** tự cập nhật trạng thái. **TV1:** thu hồi quyền hộ. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát. |
| D-63 | Thêm/bớt thành viên chỉ tạo/kết thúc bản ghi thành viên; hồ sơ hộ không đổi nếu còn người cư trú. | **TV1:** liên kết tài khoản/quyền. **TV2:** lịch sử thành viên. **TV3–TV4:** hóa đơn hộ. **TV5:** API và kiểm thử. | TV2 đã đồng ý; cần TV1, TV3–TV5 rà soát trước khi chốt. |
| D-64 | Không xóa hẳn căn hộ đã có lịch sử hộ/cư dân/hóa đơn; giữ bản ghi để bảo toàn tham chiếu. | **TV2:** căn hộ/hồ sơ. **TV3–TV4:** tham chiếu bill/giao dịch. **TV5:** xóa API và validation. | TV2 đã đồng ý; cần TV3–TV5 rà soát consumer và xử lý xóa. |
| D-65 | Cho phép xóa hẳn căn hộ chưa từng có hộ, cư dân hay hóa đơn. | **TV2:** quyền xóa căn hộ. **TV3–TV5:** xác nhận điều kiện kiểm tra liên kết trước khi xóa. | TV2 đã đồng ý; cần TV3–TV5 rà soát validation và ảnh hưởng API. |
| D-66 | Khi đổi `apartmentNumber`, giữ nguyên `Apartment.id`; hóa đơn cũ tiếp tục hiển thị số căn đã lưu lúc phát hành. | **TV2:** định danh căn hộ. **TV3–TV4:** số căn lưu trên hóa đơn/giao dịch. **TV5:** API và dữ liệu cũ. | TV2 đã đồng ý; cần TV3–TV5 rà soát vì bill là file TV3 và payment liên quan TV4. |
| D-67 | Hồ sơ hộ hiện tại được xác định từ ngày bắt đầu đã tới và ngày kết thúc chưa qua hoặc chưa có; hộ có ngày bắt đầu tương lai chưa được coi là hiện tại. | **TV1:** thời điểm có quyền hộ. **TV2:** truy vấn hộ hiện tại. **TV5:** điều kiện/API và kiểm thử ngày. | TV2 đã đồng ý; cần TV1, TV5 rà soát cách tính theo ngày địa phương của hệ thống. |
| D-68 | Quan hệ cư dân–hộ hiện tại được xác định theo ngày bắt đầu/kết thúc; một cư dân không có hai quan hệ hiện tại cùng lúc. Lần cư trú tương lai chưa được coi là hiện tại. | **TV1:** quyền truy cập theo căn/hộ. **TV2:** membership. **TV5:** validation và kiểm thử. | TV2 đã đồng ý; cần TV1, TV5 rà soát ràng buộc. |
| D-69 | Số căn hộ đang sử dụng phải duy nhất; khi đổi số, `Apartment.id` giữ nguyên và hóa đơn cũ giữ số đã lưu. | **TV2:** validation căn hộ. **TV3–TV4:** hóa đơn/thanh toán. **TV5:** API và dữ liệu cũ. | TV2 đã đồng ý; cần TV3–TV5 rà soát tương thích với dữ liệu hiện có. |
| D-70 | Ngày bắt đầu của hộ/lần cư trú không được sau ngày kết thúc. | **TV2:** validation ngày. **TV5:** API/kiểm thử. **TV1:** hiệu lực quyền. | TV2 đã đồng ý; cần TV1, TV5 rà soát cách trả lỗi. |
| D-71 | Thời gian thành viên của một hộ phải nằm trong thời gian hộ đó; khi thành viên cuối cùng rời đi, hộ cũng kết thúc. | **TV2:** dữ liệu thành viên/hộ. **TV5:** validation. **TV3–TV4:** tham chiếu bill theo thời kỳ. | TV2 đã đồng ý; cần TV3–TV5 rà soát các trường hợp đổi ngày lịch sử. |
| D-72 | Không cascade xóa bản ghi lịch sử; chỉ cho xóa căn hộ chưa từng liên kết với hộ, cư dân hoặc hóa đơn. | **TV2:** API xóa. **TV3–TV4:** bảo toàn bill/payment. **TV5:** FK và validation. | TV2 đã đồng ý; cần TV3–TV5 rà soát quy tắc xóa và tương thích dữ liệu hiện có. |

TV2 báo cáo nhóm đã duyệt mô hình nghiệp vụ căn hộ, hộ gia đình, cư dân, lịch sử cư trú và liên kết hóa đơn; trạng thái được ghi nhận tại [`docs/ERD.md`](../../ERD.md). D-01 không đưa quản lý **chủ sở hữu** căn hộ vào phạm vi hiện tại.

## 3. Câu hỏi phối hợp được ghi trước khi nhóm duyệt mô hình

Các câu hỏi dưới đây được lập trước khi TV2 xác nhận nhóm đã duyệt mô hình. Không còn là yêu cầu duyệt lại nghiệp vụ. Dùng chúng làm checklist phối hợp khi lập kế hoạch triển khai; các chi tiết kỹ thuật/API còn mở cần owner của module liên quan xác nhận.

| Mã | Câu hỏi | Người cần phối hợp/duyệt | Ảnh hưởng nếu chốt |
|---|---|---|---|
| P-01 | Phương án D-01 có được TV1, TV3, TV4, TV5 chấp thuận theo ảnh hưởng module của từng người không? | TV1, TV3–TV5. | Chốt cardinality cư trú và lưu lịch sử trong ERD; làm rõ quyền, lập hóa đơn, dữ liệu thanh toán cũ, API và kiểm thử. |
| P-02 | TV1, TV3, TV5 có xác nhận phạm vi D-04 là chỉ quản lý cư dân, chưa quản lý chủ sở hữu không? | TV1, TV3, TV5; TV4 nếu contract thanh toán có dùng thông tin chủ sở hữu. | Xác nhận phạm vi module, hồ sơ, khoản thu và dữ liệu thanh toán; chủ sở hữu không được mặc định đồng nhất với cư dân. |
| P-03 | TV1, TV3–TV5 có đồng ý quy tắc thu hồi quyền xem của đại diện cũ sau khi hóa đơn được thanh toán hoàn tất không? | TV1 về phân quyền; TV3 về trạng thái/lịch sử hóa đơn; TV4 về giao dịch; TV5 về API/kiểm thử. | Xác nhận thời điểm chuyển trạng thái thanh toán đủ tin cậy để thu hồi quyền xem; dữ liệu vẫn được lưu cho nghiệp vụ/quản trị. |
| P-04 | TV1, TV3–TV5 có đồng ý các quy tắc ngày cư trú D-11–D-16 và quyền admin tại D-19 không? | TV1, TV3–TV5. | Xác nhận hiệu lực quyền, hóa đơn/giao dịch theo ngày, quyền sửa lịch sử và kiểm tra khoảng cư trú. |
| P-05 | TV1, TV3–TV5 có đồng ý dùng `Apartment.id` ổn định theo D-17 không; dữ liệu hóa đơn hiện có lưu `apartmentNumber` sẽ được liên kết/chuyển đổi ra sao? | TV1, TV3–TV5. | Tránh mất liên kết hóa đơn/giao dịch và đảm bảo API/UI tương thích khi số căn đổi. |
| P-06 | TV1, TV3–TV5 có xác nhận D-20–D-25 và các quyền hóa đơn/thời điểm đổi đại diện tương ứng không? | TV1, TV3–TV5. | Đồng bộ vai trò chủ hộ, tài khoản, quyền hóa đơn/thanh toán và xử lý vòng đời đại diện. |
| P-07 | FK, index, xóa/cascade, kiểu ngày giờ/timezone và chuyển dữ liệu hiện có được xử lý thế nào? | TV2 cùng TV1, TV3, TV4, TV5; người quản lý database/tích hợp cần rà thay đổi schema. | Schema MySQL, dữ liệu hiện tại, toàn bộ consumer liên quan và khả năng triển khai/migration. |
| P-08 | TV1, TV3–TV5 có xác nhận vòng đời hộ và tài khoản tại D-28–D-31 không? | TV1, TV3–TV5. | Đảm bảo quyền tài khoản không cắt mất quyền thanh toán hóa đơn chưa trả; bảo toàn lịch sử hộ đã ngừng hoạt động. |
| P-09 | TV1 xác nhận cư dân tạo tài khoản theo luồng nào trước khi admin liên kết vào hộ; chủ hộ được xem trường thông tin nào của thành viên? | TV1, TV2, TV5; TV3 nếu thông tin được dùng khi lập hóa đơn. | Tách quyền xem hóa đơn khỏi quyền xem hồ sơ cá nhân; đảm bảo luồng tạo tài khoản và liên kết hộ nhất quán. |
| P-10 | “Thông tin cơ bản” đại diện hộ được xem gồm trường nào (ví dụ tên và vai trò thành viên; có bao gồm email, số điện thoại, trạng thái cư trú không)? Thành viên sửa hồ sơ của chính mình qua TV1 hay gửi yêu cầu admin? | TV1 về quyền hồ sơ; TV2 về dữ liệu hộ; TV5 về DTO/API; TV3 nếu dữ liệu liên quan hóa đơn. | Giới hạn dữ liệu cá nhân trong response và xác định cách cập nhật đúng quyền. |
| P-11 | TV1, TV5 có đồng ý D-34, D-38 và D-39 về OTP, chờ liên kết, kích hoạt và sửa hồ sơ ngay không? | TV1, TV5; TV2 xác nhận điểm liên kết hộ. | Tránh bất nhất giữa đăng ký tự phục vụ, admin liên kết hộ và profile data. |
| P-12 | TV1, TV3, TV5 có đồng ý tách loại cư trú và tình trạng hiện diện theo D-40 không; TV3 xác nhận ảnh hưởng của tạm vắng đến phí/hóa đơn như thế nào? | TV1, TV3, TV5; TV4 nếu tác động hóa đơn đã thanh toán. | Cần thống nhất trước khi đổi `ResidentStatus`, schema hoặc contract dùng chung. |
| P-13 | TV1, TV3–TV5 có xác nhận quy tắc chuyển cả hộ/chuyển riêng thành viên tại D-44–D-45 không? | TV1, TV3–TV5. | Xác nhận cập nhật liên kết tài khoản, lịch sử hộ, quyền và hóa đơn khi chuyển căn. |
| P-14 | TV3 có xác nhận D-46–D-47 về hóa đơn theo hộ/kỳ cư trú và phí khi tạm vắng không; TV1, TV4, TV5 có đồng ý tác động liên module không? | TV1, TV3–TV5. | Chốt cùng chủ bill/payment trước khi đưa quan hệ hộ–hóa đơn và quy tắc phí vào ERD/API. |
| P-15 | TV1, TV3–TV5 có đồng ý D-48–D-49 về liên kết tài khoản–cư dân và role hộ riêng với role đăng nhập không? | TV1, TV3–TV5. | Bảo đảm không nhầm quyền xác thực ứng dụng với vai trò chủ hộ/thành viên. |
| P-16 | Nếu thành viên chuyển riêng vào căn hộ đã có hộ hoạt động, họ được thêm vào hộ hiện hữu hay không được chuyển tới căn đó trong mô hình hiện tại? Nếu căn hộ trống hoặc chỉ có hộ cũ đã ngừng hoạt động, dùng hộ mới hay khôi phục hồ sơ cũ? | TV1, TV2, TV3–TV5. | Bảo đảm không tạo hai hộ đang hoạt động trong một căn và không trộn hóa đơn/hồ sơ lịch sử. |
| P-17 | TV3/TV4 có đồng ý lưu `householdId` và đại diện tại thời điểm phát hành trên hóa đơn không; TV1/TV5 xác nhận quyền truy cập tương ứng? | TV1, TV3–TV5. | Bảo đảm TV2 không tự sửa entity `Bill`/contract dùng chung và vẫn xử lý đúng hóa đơn cũ sau khi đổi đại diện. |

## 4. Tóm tắt mô hình ERD đã được nhóm duyệt

Sơ đồ dưới đây tóm tắt mô hình nghiệp vụ nhóm đã duyệt theo xác nhận của TV2 ngày 2026-12-05. [`docs/ERD.md`](../../ERD.md) là tài liệu ERD chính thức. Sơ đồ này chưa phải schema MySQL đã triển khai; các mục `Bill`/payment, API, migration và ràng buộc vật lý vẫn cần phối hợp owner.

```mermaid
erDiagram
    APARTMENT ||--o{ HOUSEHOLD : "các giai đoạn cư trú"
    HOUSEHOLD ||--|{ HOUSEHOLD_MEMBER : "có thành viên theo kỳ"
    RESIDENT ||--o{ HOUSEHOLD_MEMBER : "lịch sử cư trú"
    RESIDENT ||--|| USER : "tài khoản 1:1"
    HOUSEHOLD ||--o{ BILL : "hóa đơn của kỳ hộ"
    RESIDENT ||--o{ BILL : "đại diện tại lúc phát hành"

    APARTMENT {
        bigint id PK
        string apartmentNumber UK
        string apartmentStatus "giữ logic hiện tại; TV3 rà soát RENT"
    }
    HOUSEHOLD {
        bigint id PK
        bigint apartmentId FK
        date startDate
        date endDate "nullable"
    }
    HOUSEHOLD_MEMBER {
        bigint id PK
        bigint householdId FK
        bigint residentId FK
        date startDate
        date endDate "nullable"
        string residenceType "THUONGTRU/TAMTRU"
        string presenceStatus "PRESENT/TAMVANG; trạng thái hiện tại"
        string householdRole "HEAD/MEMBER"
    }
    RESIDENT {
        bigint id PK
        string fullName
        string email UK
    }
    USER {
        bigint id PK
        bigint residentId FK,UK
        string role "RESIDENT; không dùng HEAD làm role đăng nhập"
        boolean activation
    }
    BILL {
        bigint id PK
        bigint householdId FK "mô hình đã duyệt; chi tiết Bill phối hợp TV3/TV4"
        bigint representativeResidentIdAtIssue FK "mô hình đã duyệt; chi tiết Bill phối hợp TV3/TV4"
        string apartmentNumberAtIssue "giữ nhãn số căn lúc lập nếu Bill đã có trường này"
    }
```

### Quy tắc và ràng buộc đề xuất

- Một `HOUSEHOLD` là một hộ cư trú tại một `APARTMENT` trong một khoảng thời gian; căn hộ tối đa có một hộ hiện tại. Hộ hiện tại nếu `startDate` đã tới và `endDate` chưa có/chưa qua; hộ lịch tương lai chưa hiện hành.
- `HOUSEHOLD_MEMBER` là liên kết lịch sử giữa `RESIDENT` và `HOUSEHOLD`. Ngày bắt đầu không sau ngày kết thúc; khoảng ngày của thành viên nằm trong khoảng của hộ; cư dân tối đa có một liên kết hiện tại.
- Chủ hộ (`HEAD`) là một thành viên hiện tại; mỗi hộ đang có cư dân có đúng một chủ hộ. Đổi chủ hộ cần admin duyệt. Hóa đơn cũ giữ người đại diện tại lúc phát hành nếu TV3/TV4 chấp thuận cách lưu này.
- Tạm vắng không kết thúc membership; chỉ cập nhật `presenceStatus`, không tạo bảng lịch sử vắng mặt. `residenceType` và `presenceStatus` nằm trên `HOUSEHOLD_MEMBER`.
- Không xóa dây chuyền lịch sử. Chỉ xóa `APARTMENT` nếu chưa từng có hộ/cư dân/hóa đơn liên kết; nếu có lịch sử thì chặn xóa.
- `ApartmentStatus` và phí `RENT` giữ nguyên cho tới khi TV3 xác nhận ý nghĩa nghiệp vụ. Phí khi tạm vắng cũng cần TV3 duyệt.
- Quan hệ `BILL`–`HOUSEHOLD` và snapshot đại diện thuộc phạm vi TV3/TV4; không sửa entity `Bill` hoặc API contract trước khi hai thành viên này cùng TV1/TV5 duyệt.

### Phối hợp chi tiết triển khai theo module

| Người | Phần cần xác nhận |
|---|---|
| TV1 | Đối chiếu liên kết `User–Resident`, OTP/admin link và quyền tài khoản với mô hình đã duyệt. |
| TV3 | Lập cách triển khai liên kết hóa đơn theo hộ; xác định xử lý `ApartmentStatus.RENT` và phí khi tạm vắng theo phạm vi module. |
| TV4 | Đối chiếu dữ liệu giao dịch, trạng thái hoàn tất và quyền của đại diện cũ với module thanh toán. |
| TV5 | Phối hợp tương thích API, dữ liệu cũ, migration, validation, FK/xóa và kiểm thử. |

## 5. Quan sát kỹ thuật — chưa phải quyết định

Các mục dưới đây là nhận xét từ đọc mã tĩnh, không phải kết luận nghiệp vụ hoặc phê duyệt thay đổi:

- `User.residentId` liên kết logic với `Resident.id`.
- `Resident.apartmentNumbers` lưu tập số căn hộ dạng chuỗi; `Apartment.residentIds` lưu tập ID cư dân dạng số. Đây là hai biểu diễn liên kết đang tồn tại ở hai phía.
- `Resident.status` hiện là một trường enum đơn với các giá trị `THUONGTRU`, `TAMTRU`, `TAMVANG`. Vì thế, mô hình hiện tại không biểu diễn đồng thời loại cư trú (thường trú/tạm trú) và tình trạng hiện diện (đang ở/tạm vắng); cần nhóm quyết định nếu nghiệp vụ muốn hai khía cạnh này cùng tồn tại.
- Hai luồng tạo tài khoản tự đăng ký và admin tạo tài khoản có vẻ cập nhật liên kết căn hộ khác nhau.
- Có nhiều đường cập nhật `Resident.apartmentNumbers` và `Apartment.residentIds`; cần rà soát để xác định luồng chuẩn và khả năng dữ liệu hai phía không đồng nhất.
- Một số nhánh thêm cư dân đầu tiên vào căn hộ có gọi tạo hóa đơn/phí; thay đổi liên kết có thể tác động tới TV3 và TV4.

Các nhận xét này cần được kiểm chứng thêm khi có môi trường chạy và dữ liệu thử phù hợp. Không dùng chúng làm căn cứ tự thay schema.

## 6. Khoảng cách giữa mô hình đề xuất và mã hiện tại — rà soát tĩnh

| Khu vực | Hiện trạng quan sát | Khoảng cách/việc cần làm sau khi được duyệt | Người cần phối hợp |
|---|---|---|---|
| Căn hộ–cư dân | `Apartment.residentIds` là tập ID cư dân; `Resident.apartmentNumbers` là tập số căn hộ dạng chuỗi. Hai phía được cập nhật từ nhiều luồng service. | Thay thế dần bằng liên kết hộ và bản ghi thành viên có ngày hiệu lực; cần kế hoạch đối chiếu hai phía trước migration. | TV1, TV2, TV5; TV3/TV4 xác nhận consumer hóa đơn. |
| Hộ gia đình | Chưa thấy entity/hồ sơ `Household` trong mô hình hiện tại. | Lập kế hoạch thêm mô hình hộ theo giai đoạn/căn hộ; lưu ý đây là thay đổi schema và cần phối hợp triển khai. | TV2 chủ trì; TV1, TV3–TV5 phối hợp phần liên module. |
| Tài khoản–cư dân | `User.residentId` là ID logic; `User` và `Resident` là hai entity riêng. | Xác minh unique/FK và luồng OTP–liên kết hộ; không tự thay đổi phần auth do TV1 quản lý. | TV1, TV2, TV5. |
| Trạng thái cư trú | `Resident.status` hiện là một enum `THUONGTRU`, `TAMTRU`, `TAMVANG`. | Chuyển sang loại cư trú và trạng thái hiện diện trên bản ghi thành viên nếu TV1/TV3/TV5 duyệt. | TV2, TV1, TV3, TV5. |
| Cập nhật hai phía | `ApartmentService` có đồng bộ hai phía và có nhánh phát sinh bill khi cư dân đầu tiên vào căn; `ResidentService.updateResident` cập nhật phía Resident. | Chọn một luồng ghi chuẩn, bảo đảm cập nhật nhất quán và không phát sinh bill lặp; thay đổi phần sinh phí phải TV3 duyệt. | TV2, TV3, TV5; TV1 rà quyền. |
| Hóa đơn | `Bill` hiện lưu `apartmentNumber`; chưa có liên kết Household theo mô hình đã duyệt. | Lập chi tiết triển khai `householdId` và đại diện tại thời điểm phát hành; đây là thay đổi SHARED cần phối hợp owner. | TV3 chủ trì Bill, TV4 thanh toán, TV1 quyền, TV5 tích hợp. |
| Căn hộ và phí thuê | `ApartmentStatus` có `OCCUPIED`, `VACANT`, `RENT`; `ApartmentService` dùng `RENT` trong nhánh tạo phí. | Giữ nguyên cho tới khi TV3 xác nhận ý nghĩa và contract phí. | TV2, TV3, TV5. |

Đây là đối chiếu tĩnh, chưa xác nhận schema DB đang chạy, chưa chạy build/test và chưa đo tác động migration. Thay đổi entity/service/API cần phân loại OWNER/SHARED trong `docs/FILE_OWNERSHIP.md` trước khi triển khai.

## 7. Quy ước cập nhật nhật ký

Khi có quyết định mới, bổ sung mã, nội dung và ngày; trạng thái (`Đề xuất`, `Chờ TV... duyệt`, `Đã thống nhất`, `Từ chối`); người duyệt; các thành viên/module bị ảnh hưởng; file/API/schema liên quan; và việc tiếp theo. Chỉ chuyển mục ERD/API khỏi DRAFT khi các bên có trách nhiệm đã duyệt và nội dung được phản ánh vào tài liệu chính thức.

## 8. Tài liệu liên quan

- [Kế hoạch TV2](PLAN.md)
- [Phân công thành viên](../../TEAM_ASSIGNMENT.md)
- [Quyền phụ trách file](../../FILE_OWNERSHIP.md)
- [ERD — mô hình nghiệp vụ nhóm đã duyệt](../../ERD.md)
- [API contract](../../API_CONTRACT.md)
- [Yêu cầu hệ thống](../../REQUIREMENTS.md)

## 9. Quyết định triển khai API hộ gia đình (2026-12-06)

TV2 xác nhận các lựa chọn triển khai sau, sau khi TV1 và TV5 duyệt route, payload và quyền cho API hộ gia đình:

| Mã | Quyết định | Ảnh hưởng tới | Trạng thái |
|---|---|---|---|
| API-01 | Mỗi hộ chỉ có một yêu cầu đổi đại diện đang chờ; yêu cầu trùng trả HTTP 409. | Thành viên hộ; TV1 (tài khoản/quyền); TV5 (contract và kiểm thử). | TV2 đã chọn; cần TV5 ghi vào contract. |
| API-02 | Khi admin duyệt hoặc từ chối, lưu tên tài khoản admin và ngày xử lý; không tạo quan hệ tới bảng User. | TV1 (danh tính tài khoản); TV5 (schema/contract). | TV2 đã chọn; TV1 rà nguồn Principal, TV5 ghi vào contract. |
| API-03 | Kết thúc cư trú dùng `PUT /api/admin/household-members/{memberId}/end`, phù hợp CORS hiện tại; không đổi CORS. | TV1 (security/CORS); TV5 (contract và consumer). | TV2 đã chọn; cần TV5 ghi vào contract. |
| API-04 | Admin cập nhật `residenceType` và `presenceStatus` qua `PUT /api/admin/household-members/{memberId}/status`; chỉ cho lần cư trú hiện hành. | TV1 (quyền admin); TV5 (contract và kiểm thử). | TV2 đã đồng ý và đã thêm endpoint; cần TV1/TV5 rà route, payload, quyền và TV5 ghi vào contract. |
| M-01 | Lưu vai trò chủ hộ hiện tại trên thành viên; giữ bản ghi lịch sử đại diện riêng theo thời điểm hiệu lực. | TV1 (quyền xem hóa đơn); TV3/TV4 (hóa đơn/thanh toán lịch sử); TV5 (ERD/API). | Cập nhật theo review PR #3; cần nhóm xác nhận ERD/API trước migration. |

TV1 và TV5 đã duyệt route/payload/quyền của bộ endpoint hộ gia đình ban đầu. Endpoint cập nhật trạng thái cư trú được TV2 bổ sung sau đó theo lựa chọn ngày 2026-12-06 và đang chờ TV1/TV5 rà soát. Bộ API gồm: admin tạo hộ, xem lịch sử hộ/cư trú, thêm thành viên, cập nhật trạng thái cư trú, kết thúc cư trú, hủy lịch cư trú tương lai, quản lý yêu cầu đổi đại diện; cư dân đã đăng nhập gửi yêu cầu đổi đại diện của hộ mình.

Lựa chọn của TV2 không thay thế trách nhiệm của TV5 cập nhật `docs/API_CONTRACT.md` và phối hợp kiểm thử tích hợp. `docs/API_CONTRACT.md` vẫn theo trạng thái do TV5 quản lý.

## 10. Sửa lỗi review PR #3 (2026-12-07)

TV2 đang triển khai các sửa đổi kỹ thuật sau theo phản hồi review. Đây là trạng thái thực hiện, không phải quyết định mới về hóa đơn hay API contract:

| Mã | Nội dung | Ảnh hưởng tới | Trạng thái |
|---|---|---|---|
| REV-01 | Lưu lịch sử đại diện riêng bằng thời điểm hiệu lực; ngày cư trú vẫn là `LocalDate`. Mục M-01 cũ được thay thế. | TV1, TV3, TV4, TV5 | Đã cập nhật code/ERD trong branch; cần review nhóm và kế hoạch chuyển dữ liệu cũ. |
| REV-02 | Không duyệt đại diện mới có ngày rời trước các thành viên còn ở; một hộ đang có cư dân phải giữ đại diện hợp lệ. | TV1, TV5 | Đã cập nhật code và unit test; cần kiểm thử MySQL. |
| REV-03 | Khóa căn hộ trước khi kiểm tra/tạo giai đoạn hộ; thao tác kết thúc cư trú cũng cùng khóa. | TV5 | Đã cập nhật code và unit test thứ tự khóa; cần kiểm thử đồng thời trên MySQL. |
| REV-04 | Tuần tự hóa gửi và xử lý yêu cầu đổi đại diện theo khóa hộ, khóa yêu cầu; duyệt/từ chối không thể cùng xử lý một yêu cầu. | TV1, TV5 | Đã cập nhật code/unit test; 8 unit test TV2 qua; cần kiểm thử MySQL. |
| REV-05 | Liên kết tường minh lần cư trú trước bằng `previousMembershipId`; hủy lịch chỉ khôi phục đúng lần được nối và mở lại nhiệm kỳ đại diện cũ nếu đó là người đại diện duy nhất. | TV5 | Đã cập nhật code, DTO/controller/ERD và unit test; API contract cần TV5 rà soát. |
| REV-06 | Xóa tài khoản trong transaction; giữ Resident nếu lịch sử hộ đang tham chiếu. Vinh đã duyệt thay đổi SHARED này. | TV1 (Vinh), TV2 | Đã cập nhật; cần Vinh review chính sách tài khoản và quyền truy cập lịch sử. |

Chưa triển khai phần hóa đơn/thanh toán BD-03/BD-04; tiếp tục phối hợp TV3 (Thành) và TV4 (Phúc). Cũng chưa chốt cách migration dữ liệu hộ/đại diện đã có. PR #3 sau đó đã được merge vào `main`; các trạng thái trên là ghi nhận tại thời điểm review ngày 2026-12-07.

## 11. Chuyển đổi liên kết cư dân–căn hộ cũ (2026-12-07)

TV2 xác nhận nhóm đồng ý với các nguyên tắc chuyển đổi dưới đây. Đây là nguyên tắc nghiệp vụ/triển khai đã thống nhất, chưa phải script migration hay xác nhận schema MySQL. Không xóa liên kết cũ hoặc chạy migration trước khi có kế hoạch kiểm tra dữ liệu và người phụ trách DB rà soát.

| Mã | Quyết định | Ảnh hưởng tới | Trạng thái |
|---|---|---|---|
| TRANS-01 | Chỉ tạo dữ liệu cư trú mới từ cặp căn hộ–cư dân có mặt ở cả `Resident.apartmentNumbers` và `Apartment.residentIds`. Cặp không khớp được ghi vào danh sách đối soát cho admin; giữ nguyên dữ liệu cũ tới khi xác minh xong. | TV1 (liên kết tài khoản–cư dân), TV2 (lịch sử cư trú), TV3 (phát sinh phí), TV5 (migration/kiểm thử). | Nhóm đồng ý theo xác nhận TV2 ngày 2026-12-07; cách lưu báo cáo đối soát và thực hiện migration cần TV5 rà soát. |
| TRANS-02 | Không suy ra đại diện ban đầu từ role đăng nhập, role cư dân hay thứ tự bản ghi. Admin xác nhận đại diện cho từng hộ khi khởi tạo dữ liệu cư trú mới. | TV1 (role tài khoản), TV2 (hộ/lịch sử đại diện), TV5 (quy trình migration). | Nhóm đồng ý theo xác nhận TV2 ngày 2026-12-07; chưa chạy chuyển đổi dữ liệu. |
| TRANS-03 | Các thay đổi nơi cư trú mới đi qua luồng hộ/thành viên có ngày hiệu lực. Giữ liên kết cũ để tương thích trong giai đoạn chuyển tiếp; chỉ ngừng ghi/bỏ liên kết cũ sau khi các consumer được chuyển sang mô hình mới. | TV1 (API và tài khoản), TV2 (căn hộ/cư trú), TV3 (phí/hóa đơn), TV5 (tích hợp). | Nhóm đồng ý theo xác nhận TV2 ngày 2026-12-07; cần lập thứ tự chuyển từng consumer trước khi đổi luồng ghi. |
| TRANS-04 | Khi căn chuyển từ không có hộ cư trú hiệu lực sang có hộ cư trú hiệu lực, TV2 gọi cơ chế phí ban đầu của TV3; thêm thành viên vào hộ không gọi lại. `OWNER_OCCUPIED` không có phí thuê; `RENTAL` mới xét phí thuê. | TV2 (tạo hộ/thành viên), TV3 (quy tắc và tạo hóa đơn), TV5 (API/kiểm thử). | TV3 xác nhận quy tắc ngày 2026-12-07; TV2 phụ trách tác vụ hằng ngày dò các lịch đến hạn/quá hạn, đọc lại lịch hiện tại rồi gọi TV3. |
| TRANS-05 | Vì liên kết cũ không có ngày chuyển đến, dùng ngày chuyển đổi làm mốc bắt đầu phần lịch sử được hệ thống theo dõi; không coi đó là ngày chuyển đến thật. Hóa đơn trước mốc này không tự gán nếu thiếu căn cứ. | TV1 (quyền lịch sử), TV2 (ngày cư trú), TV3–TV4 (hóa đơn/thanh toán cũ), TV5 (đối soát). | Nhóm đồng ý theo xác nhận TV2 ngày 2026-12-07; cần dùng cùng một ngày chuyển đổi được ghi rõ trong báo cáo. |
| TRANS-06 | TV5 tạo báo cáo đối soát chỉ đọc. Với dữ liệu đã khớp hai phía và được admin xác nhận, dùng API quản trị hộ hiện có để tạo hộ/thành viên; cặp lệch đưa vào xử lý riêng. | TV1 (xác nhận dữ liệu cư dân), TV2 (tạo hộ/thành viên), TV5 (báo cáo/tích hợp). | Nhóm đồng ý theo xác nhận TV2 ngày 2026-12-07; TV5 phụ trách phương thức và định dạng báo cáo. |
| TRANS-07 | Với phí theo căn/kỳ, khóa chống trùng DB là `apartmentId + kỳ thu + feeCode`; gọi lại chỉ tạo khoản còn thiếu, không sửa hóa đơn cũ. Thời điểm gọi do chuyển từ không có hộ cư trú hiệu lực sang có hộ cư trú hiệu lực quyết định. | TV2 (sự kiện tạo hộ), TV3 (hóa đơn/đơn giá), TV5 (contract/kiểm thử). | TV3 xác nhận thay quy tắc khóa cũ (`householdId + loại phí + kỳ thu`) ngày 2026-12-07; cần đồng bộ tài liệu tích hợp và kiểm thử. |
| TRANS-08 | Sửa hồ sơ cư dân chỉ cập nhật thông tin cá nhân. Admin thay đổi nơi cư trú qua API hộ/thành viên có ngày hiệu lực; giữ liên kết cũ trong thời gian consumer được chuyển đổi. | TV1 (màn hình/API tài khoản), TV2 (cư trú), TV3 (phí phát sinh), TV5 (tích hợp). | Nhóm đồng ý theo xác nhận TV2 ngày 2026-12-07; cần rà các consumer và tách thao tác sửa hồ sơ khỏi đổi nơi cư trú. |

### Xác nhận review căn hộ và phí cư trú (2026-12-07)

Các quyết định dưới đây được ghi nhận theo phản hồi trực tiếp của TV3 và TV4. Chúng không thay thế việc TV1/TV5 rà soát API, quyền và tương thích consumer; `docs/API_CONTRACT.md` và chi tiết schema tiếp tục ở trạng thái DRAFT.

| Mã | Quyết định | Ảnh hưởng | Trạng thái |
|---|---|---|---|
| APT-01 | Căn hộ mới mặc định `VACANT`, không phát sinh phí khi tạo căn. Admin chọn `HouseholdOccupancyType.OWNER_OCCUPIED` hoặc `RENTAL` khi tạo hộ; payload cũ thiếu trường mặc định `OWNER_OCCUPIED` để tương thích. Đây chỉ là hình thức ở, không quản lý chủ sở hữu/hợp đồng thuê. Khi hộ có hiệu lực, hộ chủ ở dùng `OCCUPIED`, hộ thuê dùng `RENT`; khi căn không còn hộ cư trú hiệu lực thì về `VACANT`. Phí dịch vụ/quản lý áp dụng cho mọi hộ; phí thuê chỉ áp dụng cho hộ `RENTAL`. `ResidenceType` (thường trú/tạm trú) là thuộc tính riêng. | TV2 (mô hình hộ/trạng thái căn); TV3 (quy tắc phí); TV5 (API/consumer). | Enum, field entity, request/response và đồng bộ trạng thái cho hộ có hiệu lực hiện tại/quá khứ đã triển khai. Hộ cũ có `occupancyType` null cần TV3/TV5 thống nhất cách xử lý; không suy đoán người thuê. Hộ tương lai và trạng thái đổi theo ngày cần tác vụ TV2. API batch cũ vẫn sửa được ApartmentStatus, chờ TV5 review tương thích trước khi bỏ. |
| APT-02 | TV3 đề xuất service `com.example.demo.service.InitialFeeService.ensureInitialFees(householdId, effectiveFrom)`. TV2 phụ trách tác vụ hằng ngày, quét lịch đến hạn và quá hạn chưa xử lý; trước khi gọi phải đọc trạng thái lịch cư trú mới nhất, bỏ lịch đã hủy và dùng ngày mới nếu lịch đã đổi. Truyền ngày hiệu lực thực tế; chỉ gọi khi căn chuyển từ 0 sang 1 hộ cư trú có hiệu lực, không gọi khi chỉ thêm thành viên. Tác vụ cũng cập nhật `ApartmentStatus` theo hộ đang hiệu lực. TV3 đọc loại hộ theo `householdId`, xác định kỳ và chống trùng bằng `apartmentId + kỳ thu + feeCode`; lần gọi lại chỉ tạo khoản còn thiếu, không sửa hóa đơn cũ. | TV2 (tác vụ đến hạn/Household); TV3 (service phí); TV5 (tích hợp/kiểm thử). | TV3 xác nhận trách nhiệm tác vụ và chữ ký V1 ngày 2026-12-07; implementation/test gọi lặp chưa sẵn sàng, chưa có ngày bàn giao. Cần chốt cách nhận diện lịch chưa xử lý so với dữ liệu hộ cũ và xử lý lịch lỗi để lần quét sau thử lại. |
| APT-03 | Lịch sử thanh toán nối với Bill qua `PaymentTransaction.bill_id`; Bill lưu `apartmentNumber`. Trước khi xóa căn hộ kiểm tra lịch sử hộ, hai phía liên kết cư dân, `Bill.apartmentNumber` và `Apartment.billIds` trong cùng transaction; trả `409` nếu còn liên kết. Không cần truy vấn `PaymentTransaction` riêng khi Bill và khóa ngoại còn nguyên. | TV2 (xóa căn); TV3 (Bill); TV4 (PaymentTransaction); TV5 (API/FK). | TV4 xác nhận không cần kiểm tra giao dịch riêng. Đã triển khai guard trong backend; cần TV1/TV3/TV5 review trước merge. Bản ghi đã bị xóa hoàn toàn trước đó không thể được phát hiện nếu không có dấu vết lưu trữ. |
| APT-04 | Cập nhật căn hộ dùng ID ổn định, cho phép sửa loại căn hộ, validate payload và kiểm tra số căn hộ duy nhất nhưng cho phép giữ nguyên số của chính căn đang sửa. | TV2 (service/DTO/controller); TV5 (API contract và consumer). | Đã triển khai backend; payload hiện tại đã gửi `id`. Cần TV5 review API/error response; chưa chạy kiểm thử tích hợp. |

### Xác nhận API Household từ TV5 (2026-12-08)

TV5 xác nhận `POST /api/admin/households` nhận `occupancyType` tùy chọn và API trả lịch sử hộ trả trường này; giá trị hợp lệ là `OWNER_OCCUPIED`/`RENTAL`. Request tạo mới thiếu hoặc truyền `null` dùng mặc định `OWNER_OCCUPIED`; dữ liệu lịch sử `null` phải đối soát, không suy diễn. TV2 không cần sửa API contract chung; TV5 phụ trách cập nhật.

Đối chiếu remote `origin/main` tại `edc458c` cho thấy `docs/API_CONTRACT.md` đã có mục `INT-06A — Household API` ở trạng thái DRAFT và mô tả `occupancyType`. Mục này ghi rõ mã nguồn DTO trên branch TV2 chưa merge vào `main` và chưa được kiểm thử runtime. Giữ nguyên DRAFT tới khi TV5/TV2 hoàn tất review contract.

### Đề xuất chờ TV3 xác nhận — phí cư trú và lập hóa đơn (2026-12-08)

Các nội dung dưới đây là đề xuất TV2 chuẩn bị phản hồi câu hỏi của TV3, chưa phải quyết định đã được nhóm thống nhất. Không dùng chúng làm căn cứ đổi API contract hoặc quy tắc tính phí trước khi TV3 xác nhận.

| Mã | Đề xuất TV2 | Ảnh hưởng | Trạng thái |
|---|---|---|---|
| FEE-PROP-01 | Với lịch tương lai, chỉ gọi service khi ngày cư trú có hiệu lực đã đến; tác vụ TV2 quét lịch đến hạn/quá hạn và đọc lại trạng thái mới nhất trước khi xử lý. Với lịch nhập lùi ngày, gọi ngay sau khi lịch hợp lệ và truyền `effectiveFrom`. | TV2 (tác vụ lịch); TV3 (service phí); TV5 (contract/kiểm thử). | Chờ TV3 xác nhận thời điểm gọi và cách biểu diễn lần xử lý chờ/lỗi. |
| FEE-PROP-02 | Không chia phí quản lý theo ngày. Một phí tính theo căn hộ chỉ phát sinh một lần cho căn hộ/kỳ/mã phí; hộ đang ở vào ngày đầu kỳ chịu phí, hoặc nếu căn hộ trống ngày đầu kỳ thì hộ đầu tiên bắt đầu cư trú trong kỳ chịu phí. Tạm vắng không làm thay đổi phí hộ. | TV2 (ngày hiệu lực/hộ); TV3 (kỳ phí); TV4 (hóa đơn/thanh toán). | Chờ TV3 xác nhận, đặc biệt với phí thuê khi đổi hộ giữa kỳ. |
| FEE-PROP-03 | Nếu kỳ thu chưa mở, vẫn ghi nhận cư trú và để yêu cầu phí chờ lập bù; hóa đơn lập muộn vẫn thuộc hộ chịu phí, không chuyển sang hộ mới. Nếu hộ đã kết thúc và không còn đại diện/tài khoản phù hợp, chuyển admin đối soát. | TV1 (quyền tài khoản); TV2 (lịch cư trú); TV3 (hóa đơn); TV5 (API/kiểm thử). | Chờ TV3 xác nhận cách service trả trạng thái chờ và đối soát; cần TV1/TV5 rà quyền. |
| FEE-PROP-04 | Dùng khóa chống trùng phù hợp phạm vi: phí bắt buộc tính theo căn hộ dùng `apartmentId + period + feeCode` bất kể tạo tay, theo lô hay tự động; hai đợt đóng góp cùng loại được phân biệt theo đợt và chỉ ghi hóa đơn cho hộ tham gia. | TV2 (căn/hộ); TV3 (khoản thu/hóa đơn); TV4 (giao dịch); TV5 (contract/kiểm thử). | TV3 đã xác nhận khóa cho phí theo căn/kỳ; cách biểu diễn đợt đóng góp cần TV3 chốt. |
| FEE-PROP-05 | T06 kiểm tra chạy lại lô 100 hộ sau khi 80 hóa đơn đã tạo, chạy đồng thời bởi hai admin, và báo riêng số tạo mới/đã có/lỗi. | TV3 (lập lô/chống trùng); TV5 (kiểm thử/UI); TV2 (dữ liệu hộ). | Chờ TV3 xác nhận phạm vi nghiệm thu và thông tin kết quả trả về. |

### Việc tiếp theo

1. TV5 lập báo cáo chỉ đọc, nêu liên kết khớp/lệch và ngày chuyển đổi được dùng làm mốc theo dõi.
2. Admin xác nhận đại diện; sau đó tạo hộ/thành viên qua API hiện có cho từng trường hợp đã đối soát.
3. TV1/TV2/TV5 chuyển màn hình sửa hồ sơ sang tách thông tin cá nhân khỏi nơi cư trú; giữ liên kết cũ tới khi các consumer đã chuyển.
4. Chờ TV3 bàn giao `InitialFeeService` kèm chữ ký thực tế và T06 đạt; trước khi tích hợp, chốt cách nhận diện lịch mới cần xử lý, trạng thái chờ kỳ thu, quy tắc hộ chịu phí khi đổi hộ trong kỳ và phí thuê giữa kỳ.

### Cập nhật TV5 về scheduler và trạng thái phí (2026-12-08)

TV5 đồng ý hướng triển khai `SchedulingConfig` dùng chung, có property bật/tắt, mặc định tắt khi kiểm thử và timezone `Asia/Ho_Chi_Minh`. Chưa bật scheduler toàn hệ thống cho tới khi TV3 kiểm soát luồng nhắc hóa đơn lịch sử trong `BillService.sendPaymentReminders`. TV5 đồng ý cột nullable `Household.initial_fee_status`: `NULL` cho dữ liệu legacy (không tự động xử lý), `PENDING` cho hộ mới chờ xử lý, `COMPLETED` chỉ sau khi phí đã tạo hoặc được xác minh đủ. Khóa phí theo căn/kỳ/mã là `apartmentId + period + feeCode`. TV2 phụ trách entity/enum và xử lý trạng thái căn theo ngày; TV3 phụ trách service/phí; TV5 review migration và kiểm thử. INT-06A vẫn DRAFT; không chạy migration hoặc tự kích hoạt luồng sinh phí.

Mã TV2 hiện có entity/enum trạng thái phí, tạo hộ mới với `PENDING`, và scheduler chỉ đồng bộ trạng thái căn hộ; scheduler mặc định tắt. Không suy diễn `occupancyType = NULL` của dữ liệu cũ; giữ nguyên trạng thái căn để đối soát. Chưa tích hợp `InitialFeeService` vì TV5 đang review phần TV3 và chưa điều phối INT-06B. R02 đã chặn đổi số căn khi còn liên kết cư dân/hóa đơn với sự đồng ý của TV1/TV3; giữ nguyên số căn thì vẫn sửa được thuộc tính khác.

### Xử lý review commit `13fc8af` (2026-12-09)

| Finding | Cách xử lý TV2 | Phối hợp/giới hạn |
|---|---|---|
| R01 | Khi không có Household hiệu lực nhưng một trong hai phía legacy còn liên kết cư dân, giữ nguyên `ApartmentStatus` và ghi log để đối soát. | Không xóa liên kết legacy. |
| R02 | Khi đổi số căn, kiểm tra cả `Apartment.residentIds`, `Resident.apartmentNumbers`, `Apartment.billIds` và `Bill.apartmentNumber`; nếu còn liên kết thì trả HTTP 409. Các thuộc tính khác vẫn sửa được khi giữ nguyên số căn. | TV1 đồng ý. Không sửa snapshot hóa đơn. |
| R03 | Bỏ tự chuyển trạng thái và phát sinh hóa đơn trong luồng legacy thêm/xóa cư dân; trạng thái và phí do Household/luồng phí đã thống nhất quản lý. | TV3 đồng ý. Liên kết legacy vẫn được cập nhật để tương thích. |
| R04 | Chưa sao chép/tích hợp `InitialFeeService`. | TV3 đã push commit `d79176d`; chờ TV5 review và hướng dẫn INT-06B. |
| R05 | `HouseholdService` và scheduler dùng cùng bean `Clock` theo `Asia/Ho_Chi_Minh`; scheduler vẫn mặc định tắt. | Có test 00:05 Việt Nam khi timezone JVM là UTC. |

Không chạy migration hoặc thay đổi snapshot hóa đơn. Kiểm thử MySQL chưa chạy vì máy hiện không có `TEST_DB_URL` và cổng MySQL local không sẵn sàng.

### TV4 xác nhận luồng hóa đơn/thanh toán (2026-12-09)

TV4 xác nhận giao dịch gắn `Bill` bằng `PaymentTransaction.bill_id`; checkout và xác nhận tiền mặt nhận `Bill.id`. Quyền thanh toán/lịch sử dùng `representativeResidentIdAtIssue` tại lúc phát hành, không tra cư dân hiện ở căn. Hóa đơn lập bù có thể thanh toán khi còn tồn tại, `UNPAID`, có mã tham chiếu và snapshot đại diện hợp lệ; tài khoản cũ còn phải được TV1 cho phép truy cập giới hạn. Không xóa/tạo lại hóa đơn hoặc đổi snapshot khi chuyển hộ.

Có chênh lệch trong mô tả của TV4 về việc `Bill` chưa có `householdId`: kiểm tra mã nguồn trên `origin/main` (`2216ce4`) và `origin/feature/tv4-payment` (`a3e741d`) cho thấy `Bill` có `householdId` và `representativeResidentIdAtIssue`; `BillService.snapshotHouseholdRepresentative` gán hai trường khi tìm được hộ và lịch sử đại diện. Đây là bằng chứng mã nguồn, chưa xác nhận cột DB đã migration hay API/DTO đã trả `householdId`. Cần TV4 chỉ rõ nhánh/commit hoặc lớp dữ liệu mà nhận xét “chưa có householdId” đề cập. Không thay đổi ERD/API contract DRAFT trong lúc chờ làm rõ.

Lưu ý triển khai cần TV3 rà: `snapshotHouseholdRepresentative` chọn hộ theo ngày `Bill.createdAt`. Với hóa đơn lập bù, cần bảo đảm ngày/hộ trách nhiệm được truyền đúng theo lần cư trú chịu phí, không vô tình gắn vào hộ hiện tại; thiếu căn cứ đại diện thì để đối soát, không tự gán người đang ở.

### TV3 xác nhận quy tắc phí ban đầu và T06 (2026-12-09)

Các xác nhận dưới đây cập nhật và thay thế trạng thái “chờ TV3” trong FEE-PROP-01–05. Quy tắc nghiệp vụ đã thống nhất; tại thời điểm TV3 gửi trả lời, interface/implementation và kiểm thử T06 chưa được bàn giao. Nhánh TV3 hiện đã có các commit nêu bên dưới, nhưng chưa được TV5 review/điều phối tích hợp.

- TV2 gọi `InitialFeeService.ensureInitialFees(householdId, effectiveFrom)` khi lịch đến hạn; lịch nhập lùi gọi ngay với ngày hiệu lực gốc. Trước mỗi lần gọi, đọc lại lịch, bỏ lịch hủy và lấy ngày mới nếu đã dời. TV3 dự kiến bàn giao interface/kết quả/ví dụ ở commit đầu, xử lý và test ở commit thứ hai; chưa có SHA hoặc ngày bàn giao.
- Phí quản lý tháng tính một lần, không chia ngày: hộ ở đầu kỳ chịu; nếu căn trống đầu kỳ thì hộ đầu tiên vào trong kỳ chịu. Tạm vắng không đổi phí. Phí thuê chỉ áp dụng `RENTAL`; nếu thiếu căn cứ tính tiền thuê giữa kỳ thì riêng khoản thuê chuyển `NEEDS_REVIEW`, còn phí quản lý vẫn phát hành.
- Khi chưa mở kỳ, TV3 lưu yêu cầu theo hộ gốc, ngày hiệu lực và khoản phí, trả `WAITING_FOR_PERIOD` và tự thử lại khi kỳ mở. Nếu hộ cũ đã kết thúc, chỉ lập bù theo lịch sử hộ cũ khi đủ căn cứ; nếu thiếu thì `NEEDS_REVIEW`, không chuyển khoản nợ sang hộ mới.
- Khóa chống trùng phí bắt buộc theo căn/kỳ là `apartmentId + period + feeCode`; khoản đóng góp dùng `householdId + campaignId`. Trùng trả `ALREADY_EXISTS`, giữ hóa đơn cũ; hai chiến dịch cùng loại tách riêng, không ghi nợ hộ không tham gia.
- Tiêu chí T06: chạy lại lô 100 khi 80 đã commit phải trả 20 mới, 80 đã có, 0 lỗi; chạy đồng thời hai admin thì mỗi khóa chỉ có một hóa đơn. API trả `created`, `alreadyExists`, `failed` và chi tiết lỗi. Đây là tiêu chí nghiệm thu, chưa phải kết quả test đã chạy.

Trên `origin/feature/tv3-billing` hiện đã có interface/implementation ở `6d54ecd` (`InitialFeeService`, `DefaultInitialFeeService`, `InitialFeeResult`) và commit bàn giao `d79176d`. Đây mới là nhánh TV3; chưa được TV5 review/điều phối tích hợp INT-06B nên TV2 chưa nối service vào scheduler. Trước khi tích hợp, TV3/TV5 cần chốt cách ánh xạ kết quả từng khoản (đặc biệt `NEEDS_REVIEW`) với `Household.initialFeeStatus`, để scheduler không thử lại vô hạn hoặc đánh dấu `COMPLETED` khi còn phí chưa giải quyết. Cũng cần bảo đảm xử lý `WAITING_FOR_PERIOD` được TV3 tự retry như đã thống nhất.

### TV5 cập nhật review/migration (2026-12-09)

TV5 nhắc lại chưa bật scheduler toàn hệ thống cho tới khi TV3 kiểm soát `BillService.sendPaymentReminders`; `SchedulingConfig` vẫn có cờ bật/tắt và mặc định tắt trong test. Giữ `Household.initial_fee_status` nullable theo ba trạng thái `NULL` legacy, `PENDING`, `COMPLETED`; không kích hoạt sinh phí trước khi interface/quy tắc hoàn tất của TV3 sẵn sàng. INT-06A vẫn DRAFT.

TV5 báo migration assessment tại commit `29ae9b4` đạt 14/16 PASS, 2 REVIEW và chưa chạy migration; MySQL `bluemoon_test` của TV5 có sẵn và regression backend gần nhất họ chạy đạt 41/41. Đây là kết quả từ máy TV5, không phải kết quả local. TV5 dự kiến chạy test nhánh TV2 riêng; cần gửi họ commit hiện tại `f685c57` để review/test sau các sửa R01–R03/R05. Không chạy migration trên máy TV2.

### Xử lý review bổ sung R02/R03/R05 (2026-12-09)

TV1 và TV3 đồng ý dùng cùng khóa hàng `Apartment` theo ID trong các luồng ghi liên quan. Khi đổi số căn, TV2 khóa theo ID, làm mới entity sau khi lấy khóa rồi kiểm tra lại số căn và liên kết; khi thêm/xóa liên kết cư dân và tạo hóa đơn, các luồng giữ khóa căn hộ trong cùng transaction. Khóa nhiều căn theo ID tăng dần để tránh khác thứ tự khóa giữa các luồng. Không đổi snapshot hóa đơn.

R03: overload `ApartmentService.deleteResident(Resident)` sao chép tập số căn trước khi gỡ liên kết, rồi cập nhật liên kết ở phía `Apartment`; thêm test gọi đúng overload mà `UserService` dùng. Luồng đồng bộ cư dân legacy trong `ResidentController` cũng chuyển sang phương thức cập nhật có khóa và không tự đặt trạng thái căn.

R05: thêm test hủy lịch cư trú lúc 00:05 `Asia/Ho_Chi_Minh` trong khi timezone JVM là UTC. Bộ unit/controller mục tiêu đạt 32/32 PASS. Hai test concurrency MySQL cho thêm cư dân/tạo hóa đơn đồng thời với đổi số căn đã được thêm và biên dịch thành công nhưng chưa chạy: `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD` chưa cấu hình và cổng 3306 không hoạt động. R04 tiếp tục DEFERRED sang INT-06B; không migration, không bật scheduler và chưa push các thay đổi review này.
