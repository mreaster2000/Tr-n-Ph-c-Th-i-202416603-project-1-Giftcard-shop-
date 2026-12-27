# Website Cửa hàng Thẻ quà tặng và E-Voucher (Project I)

**Sinh viên thực hiện:** Trần Phúc Thái — MSSV: `202416603`  
**Đơn vị:** Trường Công nghệ Thông tin và Truyền thông, Đại học Bách khoa Hà Nội

## Giới thiệu

Ứng dụng web thương mại điện tử chuyên phân phối thẻ nạp game (Steam, Valorant, PUBG Mobile, Genshin Impact, PlayStation, Xbox, Nintendo, Roblox...), thẻ dịch vụ số (Netflix, Spotify, Discord Nitro, Adobe, NordVPN...) và phiếu mua hàng điện tử tại Việt Nam (Starbucks, KFC, Highlands Coffee, Grab, Agoda, Traveloka, CGV, Lotte Cinema).

Hệ thống được thiết kế theo mô hình giao mã điện tử tức thì (`INSTANT_DIGITAL`), loại bỏ địa chỉ giao nhận vật lý, tự động kiểm soát tồn kho giữ chỗ khi thanh toán và cấp mã kích hoạt ngay sau khi giao dịch được xác nhận.

## Tính năng chính

### Phân hệ Khách hàng
- **Danh mục & Tìm kiếm:** 36 sản phẩm số với ảnh thẻ thương hiệu chính thức, phân cấp danh mục 3 cấp, lọc đa tiêu chí (danh mục, nền tảng, khu vực, khoảng giá, giảm giá), sắp xếp và phân trang.
- **Tài khoản & Bảo mật:** Đăng ký/đăng nhập bằng JWT, cập nhật hồ sơ, đổi mật khẩu, quên và đặt lại mật khẩu bằng mã OTP 6 chữ số có thời hạn 15 phút.
- **Giỏ hàng, Yêu thích & Khuyến mãi:** Quản lý giỏ hàng, lưu danh sách yêu thích (Wishlist), áp mã giảm giá (Coupon) có kiểm tra điều kiện đơn tối thiểu và giới hạn lượt dùng.
- **Thanh toán số & Cấp mã tự động:** Hỗ trợ quét mã VietQR / MoMo chuẩn EMVCo (dựng SVG trực tiếp phía trình duyệt, xác thực callback bằng chữ ký HMAC-SHA512) và thanh toán 1 chạm bằng Ví nội bộ (Store Wallet); mở khóa mã thẻ ngay tại Lịch sử đơn hàng và Kho mã cá nhân (Key Vault).
- **Đánh giá & Bình luận:** Chấm điểm sao (1–5 sao, chống trùng lặp theo cặp người dùng–sản phẩm) và gửi nhận xét chi tiết.

### Phân hệ Quản trị (5 tab)
- **Dashboard:** Thống kê tổng doanh thu, số đơn thành công/hủy, tổng khách hàng, biểu đồ doanh thu 12 tháng và Top 5 sản phẩm bán chạy.
- **Đơn hàng (Orders):** Lọc trạng thái, cập nhật vòng đời đơn (`PENDING` → `CONFIRMED` → `SHIPPED` → `DELIVERED` / `CANCELLED`), đồng bộ tồn kho 3 trạng thái (`physical`, `reserved`, `available`), tác vụ nền tự hủy đơn `PENDING` quá 15 phút (`OrderScheduler`), và xuất danh sách đơn hàng ra tệp CSV chuẩn Excel (UTF-8 BOM).
- **Sản phẩm (Products):** Thêm, sửa, xóa sản phẩm, quản lý tùy chọn giao mã và cảnh báo tồn kho thấp.
- **Mã giảm giá (Coupons):** Tạo mới, bật/tắt trạng thái kích hoạt và xóa mã khuyến mãi.
- **Người dùng (Users):** Tìm kiếm/lọc theo vai trò, phân quyền `ROLE_ADMIN` / `ROLE_USER` (chặn tự hạ quyền), điều chỉnh số dư ví có lưu sổ cái giao dịch, và xuất danh sách người dùng ra tệp CSV chuẩn Excel.

## Công nghệ sử dụng

| Thành phần | Công nghệ |
| :--- | :--- |
| **Backend** | Java 17, Spring Boot 4.1.3, Spring Security (JWT), Spring Data JPA / Hibernate |
| **Cơ sở dữ liệu** | MySQL 8 (khóa lạc quan `@Version`, chỉ mục truy vấn) |
| **Frontend** | HTML5, CSS3, JavaScript thuần (`qr.js` vẽ mã QR EMVCo offline), phục vụ trực tiếp trên cổng `5432` |
| **Kiểm thử & Tài liệu API** | JUnit 5 (32 test tích hợp), Postman (58 request), Swagger UI (`/swagger-ui.html`) |
| **Triển khai** | Maven Wrapper (`mvnw.cmd` / `./mvnw`), Docker & Docker Compose |

## Cấu trúc thư mục

```text
.
├── backend/       # Mã nguồn Spring Boot (17 REST Controllers, 60 endpoint, 32 test JUnit 5)
├── frontend/      # 13 trang giao diện Storefront & Admin (HTML/CSS/JS) và ảnh thẻ sản phẩm
├── database/      # Kịch bản khởi tạo MySQL 8 (schema.sql) và sơ đồ Workbench (SQL.mwb)
├── postman/       # Bộ sưu tập Postman đầy đủ 58 request (GiftcardShop.postman_collection.json)
├── docs/          # Báo cáo LaTeX (Overleaf) và slide thuyết trình
├── scripts/       # Kịch bản kiểm thử luồng API đầu-cuối (smoke-test.sh)
├── run-dev.bat    # Chạy nhanh toàn bộ hệ thống trên Windows (MySQL 8)
└── docker-compose.yml
```

## Hướng dẫn cài đặt và chạy cục bộ

### Yêu cầu
- **JDK 17** trở lên (đã tích hợp sẵn `mvnw.cmd` / `./mvnw`, không cần cài Maven ngoài).
- **MySQL 8** đang chạy tại `localhost:3306`.

### Các bước thực hiện
1. **Tạo cơ sở dữ liệu MySQL** (hoặc nạp toàn bộ lược đồ mẫu):
   ```bash
   mysql -u root -p < database/schema.sql
   ```
   *(Hibernate cấu hình `ddl-auto=update` nên có thể chỉ cần tạo database rỗng `giftcard_shop`.)*

2. **Cấu hình mật khẩu MySQL cục bộ:**  
   Sao chép `backend/src/main/resources/application-local.properties.example` thành `backend/src/main/resources/application-local.properties` (tệp này đã có trong `.gitignore`) và điền thông tin đăng nhập MySQL:
   ```properties
   spring.datasource.username=root
   spring.datasource.password=mat_khau_mysql_cua_ban
   ```

3. **Khởi chạy ứng dụng:**
   - **Windows:** chạy tệp `run-dev.bat` (nhấp đúp hoặc chạy trong PowerShell).
   - **Linux / macOS / Git Bash:** chạy `./run-dev.sh`.
   - **Docker Compose:** chạy `docker compose up --build`.

4. **Truy cập trên trình duyệt:**
   - Cửa hàng: `http://localhost:5432/site.html`
   - Danh mục sản phẩm: `http://localhost:5432/Catalog.html`
   - Trang quản trị: `http://localhost:5432/Admin.html`
   - Tài liệu Swagger UI: `http://localhost:5432/swagger-ui.html`

## Tài khoản và mã giảm giá mẫu

Hệ thống tự động nạp sẵn dữ liệu lần đầu qua `DataInitializer`:

| Vai trò | Email | Mật khẩu | Ghi chú |
| :--- | :--- | :--- | :--- |
| Khách hàng | `user@giftcard.com` | `user123` | Có sẵn số dư ví `1.500.000đ` để thử thanh toán |
| Quản trị viên | `admin@giftcard.com` | `admin123` | Toàn quyền truy cập 5 tab tại `Admin.html` |

Mã khuyến mãi mẫu: `WELCOME10` (giảm 10%, tối đa 200.000đ từ đơn 100.000đ), `GAMER50K` (giảm 50.000đ từ đơn 300.000đ), `FLASH15` (giảm 15%, tối đa 300.000đ từ đơn 500.000đ).

## Kiểm thử

- **Chạy bộ 32 kiểm thử tự động JUnit 5:**
  ```powershell
  cd backend
  .\mvnw.cmd test
  ```
- **Kiểm thử API bằng Postman:** Mở Postman → **Import** tệp `postman/GiftcardShop.postman_collection.json` (58 request chia theo 6 nhóm, tự động lưu JWT sau khi đăng nhập) → chạy từng request hoặc chọn **Run collection** khi máy chủ đang chạy trên `http://localhost:5432`.

## Nguồn tham khảo

Cấu trúc Backend ban đầu được tham khảo từ dự án mã nguồn mở `Cuongverse/ecommerce-and-order-management-web`, sau đó thiết kế lại toàn bộ nghiệp vụ, giao diện và cơ sở dữ liệu cho mô hình cửa hàng thẻ quà tặng và e-voucher kỹ thuật số.
