# BlueMoon — Bảo mật dependency

## FINAL-05D — V1.0

Baseline `1c28bdc1dd7d72cea8b8a754936893e4d2eb76bc`. TV5 điều phối. Đo với Java 17, Maven 3.9.9, Node 24 và npm 10.8.2 cho cài đặt theo lockfile.

| Nguồn và đơn vị đếm | Baseline | Ứng viên |
|---|---|---|
| npm audit, mục package gồm ảnh hưởng bắc cầu | 68: 1 critical, 17 high, 46 moderate, 4 low | 67: 0 critical, 16 high, 47 moderate, 4 low |
| Maven tree + OSV, ID advisory có thể cùng CVE | 234 tọa độ, 35 bị ảnh hưởng, 143 ID | 235 tọa độ, 17 bị ảnh hưởng, 32 ID: 3 critical, 10 high, 19 moderate theo nguồn OSV |

Các bảng chi tiết theo phiên bản, scope, direct/transitive, advisory, bản sửa và rủi ro kiểm thử nằm trong `target/final-05/05D-npm-findings.csv` và `05D-maven-findings.csv` của hồ sơ local. Tổng npm và OSV đo theo đơn vị khác nhau.

### Đã xử lý

- Spring Boot 3.4.3 → 3.5.16 cùng Java 17, Security 6.4.3 → 6.5.11 và Connector/J 9.1.0 → 9.7.0. BlueMoon gọi BCrypt và dùng Mail auto-configuration với STARTTLS. Nhóm CVE-2025-22228/22234 và CVE-2026-40992 đã nằm ngoài dải bị ảnh hưởng sau nâng. Hồi quy auth/OTP/JWT và khởi động JDBC đã đạt. [BCrypt](https://spring.io/security/cve-2025-22228/) · [Hồi quy BCrypt](https://spring.io/security/cve-2025-22234/) · [Mail](https://spring.io/security/cve-2026-40992/) · [Yêu cầu hệ thống Boot](https://docs.spring.io/spring-boot/3.5/system-requirements.html)
- Tomcat 10.1.63 và Jackson BOM 2.21.8 được ghim đồng nhất cho nhóm artifact tương ứng. OSV trên cây ứng viên không còn các mục Tomcat và Jackson được ghi nhận ở lượt trung gian. Đây là dependency runtime dùng cho HTTP và JSON. Giữ các patch cùng nhánh để giảm rủi ro tương thích. [Tomcat 10.1](https://tomcat.apache.org/security-10.html) · [Jackson release notes](https://github.com/FasterXML/jackson-databind/blob/3.x/release-notes/VERSION-2.x)
- Override `sockjs → websocket-driver` từ 0.7.5 lên 0.8.3. Đây là transport của chuỗi dev server CRA. Lockfile chỉ đổi mục driver và thông tin tùy thuộc của nó. Audit xóa mục critical của driver. SockJS `/info` và WebSocket echo hợp lệ qua loopback đạt. [CVE-2026-140004](https://github.com/advisories/GHSA-v36f-rjg3-3v46) · [CVE-2026-144302](https://github.com/advisories/GHSA-pgmr-8h6h-x8vv)

### Còn mở

| Nhóm | Phạm vi thấy trong V1 và xử lý tiếp |
|---|---|
| Spring Web MVC 6.2.19, CVE-2026-47890 và CVE-2026-47884 | OSV/GitHub đánh critical, Spring đánh low/medium và nêu điều kiện SSE view fragments hoặc XsltView. Rà mã không thấy hai đường dùng trong V1. Bản OSS được nêu là 7.0.9, vượt nhánh Framework của Boot 3.5. [SSE](https://spring.io/security/cve-2026-47890/) · [XsltView](https://spring.io/security/cve-2026-47884/) |
| Netty handler 4.1.135.Final, CVE-2026-75595 và HTTP transitive | Critical ở cây dependency. Điều kiện chính là listener Netty dùng mTLS và chọn context theo SNI. Backend V1 đã chạy bằng Tomcat và chưa thấy listener đó. Nếu dùng Netty trên đường mạng, cần nâng BOM 4.1 có vá và kiểm tra Redis/gRPC trước triển khai. [Advisory SNI](https://github.com/advisories/GHSA-c4c3-7fpv-j4q5) · [Netty releases](https://github.com/netty/netty/releases) |
| POI/iText, Commons IO, Log4j, Guava, gRPC và Apache HTTP | Còn trong classpath backend. Đã thấy POI xuất workbook; chưa xác minh đường nhận tài liệu không tin cậy, Log4j server hoặc gRPC listener trong ứng dụng. Giữ các mục chưa phân tích hết ở trạng thái mở. Rà bản sửa ở inventory và dùng fixture xuất file/client trước khi nâng. |
| React Router và CRA | React Router 6.30.6 là runtime CSR, còn advisory matching; 7.18.3 là mức vá công bố cho vấn đề theo dõi, cần regression đầy đủ với major 7. CRA có các mục build/dev/test khác và được khai báo trong dependencies, nên npm audit không đại diện mức lộ của bundle tĩnh. V1 dùng dev server loopback. [Route matching](https://github.com/advisories/GHSA-x8j4-g9rr-8j87) · [CRA](https://react.dev/blog/2025/02/14/sunsetting-create-react-app) |
| Image và dịch vụ ngoài | Scout quét digest MySQL local `dda33f32…` với bộ lọc critical/high, trả 5 critical và 40 high. Bốn critical thuộc Go stdlib theo SBOM, một thuộc Certifi. Chưa xác định khả năng tiếp cận trên luồng MySQL của V1 và chưa thay image. Log `05D-scout-mysql.log` chứa CVE và bản sửa. Còn thiếu scan image backend triển khai theo digest. Email thật và SePay thật BLOCKED. |

### Nhật ký kiểm chứng FINAL-05D

Backend 100/100 test mục tiêu, đóng gói PASS, JAR cuối khởi động với Hibernate validate và runner chỉ trên `bluemoon_final05_test`. Probe chưa xác thực trả 401. Frontend `npm ci` PASS, 116/116 Jest, production build PASS có cảnh báo, smoke Chrome đưa route admin về đăng nhập. Không chạy full suite local. Bộ CI GitHub kiểm tra rộng hơn vì BOM thay đổi. Năm file local và nhật ký công việc đang có được giữ nguyên.

## Lịch sử INT-04A/B

Ngày 06/12/2026. TV5 thực hiện trên `feature/tv5-integration`, baseline `25de229d74015e3582402702580900154edf5fad`. Công cụ dùng trong lượt này gồm Node.js 24.23.0, npm 11.21.3, npm 10.8.2 để đối chiếu cài sạch, Temurin 17.0.21.1, Maven 3.9.9 và Maven Dependency Plugin 3.8.1. Node trong hướng dẫn local vẫn là baseline lịch sử 20.18.0.

## Kết quả trước và sau

| Phép đo | Trước | Sau |
|---|---|---|
| `npm audit --json` | 62 mục, gồm 1 critical, 18 high, 39 moderate, 4 low | 61 mục, gồm 1 critical, 17 high, 39 moderate, 4 low |
| `npm audit --omit=dev --json` | Cùng phân bố với audit đầy đủ | Cùng phân bố với audit đầy đủ |
| Maven dependency tree và OSV | 234 mục Maven theo tọa độ, phiên bản và scope. OSV khớp 35 mục và trả 143 ID khác nhau | POM giữ nguyên, kết quả trước sửa tiếp tục áp dụng cho cây Backend này |
| Image Docker | Docker Scout 1.28.0 yêu cầu đăng nhập, Docker engine từ chối quyền truy cập trong phiên kiểm tra | UNVERIFIED. Cần quét theo digest của image thực tế |

Hai lượt npm audit trước/sau đều trả mã 1 vì còn mục được phát hiện. Số đếm npm gồm các package chịu ảnh hưởng gián tiếp. ID OSV có thể gồm nhiều nguồn cho cùng vấn đề. Kết quả hai hệ sinh thái không cộng chung. Mốc lịch sử INT-02B là 33 mục npm. Lượt này dùng dữ liệu advisory hiện tại nên lấy 62 làm mốc so sánh cho bản sửa.

## Frontend

**FIX NOW, đã loại bỏ `sharp@0.33.5`.** `npm explain sharp` xác nhận đây là dependency trực tiếp và lockfile không có package khác khai báo phụ thuộc vào nó. Rà mã nguồn và cấu hình không thấy chỗ dùng. Các advisory về libvips, libheif và librsvg có bản sửa tương ứng từ 0.35.0, 0.35.4 và 0.35.5. Gỡ package và tái tạo lockfile bỏ 27 mục, gồm các binary theo nền tảng và dependency riêng của `sharp`. Giữ mục YAML tùy chọn của Tailwind từ lockfile cũ sau khi npm tự lược bỏ mục đó. Các mục dependency còn lại giữ nguyên dữ liệu, version, nguồn registry và integrity. Audit sau sửa chỉ mất mục high `sharp`. [libvips](https://github.com/advisories/GHSA-f88m-g3jw-g9cj) · [libheif](https://github.com/advisories/GHSA-rgj7-g3m4-5g8c) · [librsvg](https://github.com/advisories/GHSA-wq5f-xc86-pv6w)

| Phân loại | Chuỗi, ảnh hưởng và điều kiện xử lý |
|---|---|
| FIX WITH APPROVAL | Dev server/HMR: `react-scripts@5.0.1 → webpack-dev-server@4.15.2 → sockjs@0.3.24 → websocket-driver@0.7.5`. CVE-2026-140004 là mục critical, được sửa ở 0.8.0. Mốc 0.8.3 bao phủ cả nhóm advisory WebSocket trong audit. `sockjs` hiện yêu cầu `^0.7.4`. Dev server có bản vá 5.2.6 cho các advisory được ưu tiên. Advisory của middleware 5.3.4 liệt kê các bản vá 7.4.6 và 8.3.0, với điều kiện `publicPath` thiếu dấu `/` ở cuối. Chưa xác minh điều kiện này trong dev server đang chạy. Việc nâng theo chuỗi cần kiểm tra tương thích CRA, HMR và môi trường dev. Trước khi chốt phương án, giữ dev server trên loopback và dùng build tĩnh khi triển khai. [CVE-2026-140004](https://github.com/advisories/GHSA-v36f-rjg3-3v46) · [WebSocket 0.8.3](https://github.com/advisories/GHSA-pgmr-8h6h-x8vv) · [Dev server](https://github.com/advisories/GHSA-m28w-2pqf-7qgj) · [Middleware](https://github.com/advisories/GHSA-g84c-rxfj-3j2c) |
| FIX WITH APPROVAL | Runtime trình duyệt: `react-router-dom@6.30.6 → react-router@6.30.6`. BlueMoon dùng `BrowserRouter`. Advisory route matching cần tối thiểu 7.18.3 trên nhánh 7.x và npm đề xuất `react-router-dom@7.18.7`, vượt major hiện tại. Cần kiểm thử route, điều hướng và guard khi duyệt nâng. Đường SSR hydration là NOT APPLICABLE WITH EVIDENCE trong cấu hình hiện thấy vì entry point chỉ khởi tạo ứng dụng CSR. [Route matching](https://github.com/advisories/GHSA-x8j4-g9rr-8j87) · [SSR hydration](https://github.com/advisories/GHSA-337j-9hxr-rhxg) |
| DEFERRED WITH REASON | Tooling CRA: `@svgr/webpack → svgo@1.3.2 → nth-check@1.0.2`, `resolve-url-loader → postcss@7.0.39` và `workbox-build → rollup-plugin-terser → serialize-javascript@4.0.0`. Audit cũng thấy `serialize-javascript@6.0.2`. Các bản vá đại diện là `nth-check@2.0.1`, `svgo@2.8.4` `postcss@8.5.23` và `serialize-javascript@7.1.3`. Cùng nhóm còn có Jest/ESLint, `glob`, `rimraf`, `jsdom`, proxy agent và `uuid`. Tách phương án tooling tương thích, kiểm tra build, test và HMR trước khi thay chuỗi. [SVGO](https://github.com/advisories/GHSA-w27v-7q3p-w38r) · [PostCSS](https://github.com/advisories/GHSA-fxqj-rqcc-2cmp) · [Serialize JavaScript](https://github.com/advisories/GHSA-m5mm-p8h7-m29v) · [Trạng thái CRA](https://react.dev/blog/2025/02/14/sunsetting-create-react-app) |
| DEFERRED WITH REASON | `react-scripts → bfj@7.1.0 → jsonpath@1.3.0 → underscore@1.13.6`. Bản vá `underscore@1.13.8` đã có, nhưng `jsonpath@1.3.0` ghim đúng 1.13.6. Cần bản cập nhật upstream hoặc một đợt xác minh override cho chuỗi build. [CVE-2026-27601](https://github.com/advisories/GHSA-qpx9-hpmf-5gmw) |

`react-scripts` nằm trong `dependencies`, nên các package build/dev/test ở trên vẫn xuất hiện trong `--omit=dev`. Mức độ ảnh hưởng thực tế phụ thuộc vào đường chạy và môi trường triển khai. `npm outdated` được dùng để đối chiếu phiên bản, không dùng làm danh sách nâng cấp tự động.

## Backend và image

| Phân loại | Phiên bản thực tế, ảnh hưởng và điều kiện xử lý |
|---|---|
| FIX WITH APPROVAL | BOM Spring Boot **3.4.3** quản lý Framework **6.2.3**, Security **6.4.3**, Spring Data JPA **3.4.3**, Hibernate **6.6.8.Final**, Tomcat **10.1.36** và Connector/J **9.1.0**. BlueMoon dùng BCrypt, nên ưu tiên CVE-2025-22228 và mốc 6.4.5 trở lên đã xử lý cả hồi quy 6.4.4. Boot Mail dùng STARTTLS trong cấu hình repo. CVE-2026-40992 có bản sửa Boot 3.4.17 Enterprise hoặc 3.5.15 OSS, và advisory có hướng dẫn xác minh hostname SMTP. TV1/TV5 cần xác minh cấu hình triển khai và hồi quy auth/mail. Patch BOM 3.4.13 là bản OSS cuối của nhánh 3.4, hữu ích cho một phần chuỗi nhưng chưa xử lý hết. [BCrypt](https://spring.io/security/cve-2025-22228/) · [Hồi quy BCrypt](https://spring.io/security/cve-2025-22234/) · [Boot Mail](https://spring.io/security/cve-2026-40992/) · [Boot 3.4.13](https://spring.io/blog/2025/12/18/spring-boot-3-4-13-available-now/) |
| FIX WITH APPROVAL | Tomcat 10.1.36 khớp các advisory, gồm CVE-2025-48988 về multipart được sửa ở 10.1.42. Oracle liệt kê Connector/J 9.1.0 trong dải CVE-2025-30706, với 9.3.0 là bản GA tiếp theo ngoài dải. Các mục Framework, Jackson, Netty, Logback, Log4j, HTTP client và Thymeleaf cần rà theo BOM mục tiêu, khởi động Spring context và kiểm thử JDBC trên schema riêng. [Tomcat 10.1](https://tomcat.apache.org/security-10.html) · [Oracle CPU](https://www.oracle.com/security-alerts/cpuapr2025.html#AppendixMSQL) |
| DEFERRED WITH REASON | `xdocreport@2.0.4 → poi-ooxml@5.2.0` và `com.lowagie:itext@2.1.7`. POM còn khai báo trực tiếp `com.itextpdf:itextpdf@5.5.13.3`. Bản sửa POI cho CVE-2025-31672 là 5.4.0. Nhà phát hành iText 5 khuyến nghị 5.5.13.7. Rà tĩnh tìm thấy luồng tạo workbook để xuất Excel, chưa thấy luồng nhập OOXML hoặc chỗ gọi trực tiếp iText 5. Cần chốt phạm vi xuất tài liệu với owner và kiểm thử fixture trước khi đổi họ thư viện. [Apache POI](https://poi.apache.org/index.html) · [iText 5.5.13.7](https://kb.itextpdf.com/it5kb/release-itext-5-5-13-7) |
| NOT APPLICABLE WITH EVIDENCE | Với đường JWT đã rà, `jjwt-impl@0.12.3` nằm trong dải CNA công bố cho CVE-2026-142242, nhưng `JwtService` ký HS256 và dùng `parseSignedClaims`, chưa thấy xử lý JWE nén tương ứng. CVE-2026-47834 của Spring Data JPA cần native query với đầu vào sắp xếp phù hợp, điều kiện chưa thấy trong repository hiện tại. Đánh giá lại nếu các đường dùng này được thêm. [CVE JJWT](https://raw.githubusercontent.com/CVEProject/cvelistV5/main/cves/2026/142xxx/CVE-2026-142242.json) · [CVE Spring Data JPA](https://spring.io/security/cve-2026-47834/) |
| UNVERIFIED | Compose ghim `mysql:8.4.13.1`. Backend Dockerfile dùng `maven:3.9.4-eclipse-temurin-17` và `openjdk:17`. Cần quyền đọc image hoặc scanner truy cập registry để ghi digest, SBOM và advisory của từng image. Maven tree và OSV chỉ bao phủ dependency Maven. |

Nguồn dữ liệu gồm npm Registry, [OSV Query Batch](https://google.github.io/osv.dev/post-v1-querybatch/), Maven Central và advisory của nhà phát hành. JSON/log thô và bản kiểm thử sạch nằm trong thư mục `target` bị Git bỏ qua. Các advisory nêu theo phiên bản và đường dùng, chưa được tái hiện trong ứng dụng.

## Kiểm thử và bước tiếp theo

| Kiểm tra | Kết quả |
|---|---|
| `npm ci` và `npm ls --all` | PASS với npm 10.8.2 trong hai bản sao nguồn sạch. Trước và sau đều cài được YAML 2.9.1 riêng cho `postcss-load-config` và giữ `react-error-overlay@6.1.0`. Sau sửa cây đã cài không còn `sharp`. Với npm 11.21.3, cài sạch sau sửa qua nhưng `npm ls` báo `ELSPROBLEMS` ở optional peer YAML. Chưa kiểm tra cài sạch npm 11 ở baseline. |
| Frontend build | PASS trước và sau bằng `npm run build`. Còn cảnh báo ESLint. Bản sau được build trong bản sao nguồn sạch với manifest và lockfile đã đối chiếu. |
| Frontend Jest | NOT APPLICABLE. Lệnh `npm test -- --watchAll=false --runInBand` trả mã 1 với `No tests found` cả trước và sau. |
| Smoke giao diện | PASS trước và sau. Chrome headless tải build tĩnh qua loopback và hiển thị form `/auth/sign-in`. |
| Backend | PASS cho Maven dependency tree trên Java 17. Build và Spring context NOT RUN vì POM giữ nguyên. |
| Kiểm thử tích hợp | NOT RUN cho đăng nhập với tài khoản test, kết nối API, OTP và SePay. Rà tĩnh không thấy `sharp` trên đường chạy ứng dụng. |

INT-04A hoàn tất rà npm và Maven. Image Docker còn UNVERIFIED. INT-04B đạt trong phạm vi gỡ `sharp`, các nhóm còn lại chờ quyết định tương thích hoặc quyền xác minh.

INT-05 có thể chuẩn bị job cài từ lockfile, build frontend và Maven trên Java 17. Cần thống nhất Node/npm dùng trong CI, xử lý optional peer nếu chọn npm 11, dùng schema MySQL riêng cho `contextLoads` và phân loại advisory baseline trước khi đặt ngưỡng chặn. CI chưa được cấu hình trong INT-04A/B.
