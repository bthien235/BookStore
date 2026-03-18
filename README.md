# BookStore Web Application

[English README](README.en.md)

Ứng dụng web bán sách full-stack được xây dựng bằng Spring Boot, Thymeleaf, Spring Security và MySQL. Dự án bao gồm luồng mua hàng cho người dùng, khu vực quản trị, voucher giảm giá, tính phí vận chuyển và tích hợp thanh toán MoMo.

## Tổng quan

Đây là dự án Java Web dùng để quản lý và bán sách online, hỗ trợ đồng thời hai nhóm người dùng:

- Người dùng có thể xem sách, tìm kiếm và lọc sản phẩm, quản lý giỏ hàng, đặt hàng, quản lý địa chỉ và cập nhật thông tin tài khoản.
- Quản trị viên có thể quản lý sách, danh mục, đơn hàng, voucher và theo dõi thống kê dashboard.

## Tính năng chính

### Người dùng

- Đăng ký và đăng nhập
- Đăng nhập JWT với token lưu trong cookie
- Đăng nhập Google OAuth2
- Quên mật khẩu và đặt lại mật khẩu qua email
- Quản lý tài khoản:
  - Cập nhật số điện thoại
  - Đổi mật khẩu
  - Đổi email bằng OTP xác thực
- Duyệt danh sách sách với:
  - Tìm kiếm
  - Lọc theo danh mục
  - Lọc theo giá
  - Lọc theo trạng thái tồn kho
  - Sắp xếp
- Trang chi tiết sách và sách liên quan
- Gợi ý tìm kiếm ở landing page và trang danh sách
- Quản lý giỏ hàng
- Mua ngay từ danh sách hoặc trang chi tiết
- Thanh toán với:
  - Chọn địa chỉ nhận hàng
  - Áp mã voucher
  - Tính phí vận chuyển
  - Thanh toán khi nhận hàng
  - Thanh toán qua MoMo
- Xem lịch sử đơn hàng và chi tiết đơn hàng
- Người dùng có thể hủy đơn theo điều kiện nghiệp vụ

### Quản trị viên

- Dashboard thống kê:
  - Doanh thu
  - Số lượng đơn hàng
  - Sách bán chạy
  - Khách hàng nổi bật
  - Lọc theo khoảng ngày
- Quản lý sách:
  - Thêm, sửa, ẩn mềm
  - Upload ảnh bìa hoặc dùng URL ảnh
- Quản lý danh mục
- Quản lý đơn hàng với các trạng thái:
  - `PENDING`
  - `CONFIRMED`
  - `PROCESSING`
  - `SHIPPING`
  - `DELIVERED`
  - `CANCELED`
- Quản lý voucher:
  - Giảm theo phần trăm hoặc số tiền cố định
  - Giới hạn lượt dùng
  - Giới hạn theo từng người dùng
  - Bật/tắt trạng thái hoạt động
- API JSON cho dashboard và danh sách đơn hàng admin

### Tích hợp ngoài

- Cổng thanh toán MoMo
- GHN API cho địa chỉ và phí vận chuyển
- SMTP để gửi email quên mật khẩu và OTP

## Công nghệ sử dụng

- Java 25
- Spring Boot 4.0.3
- Spring MVC
- Spring Security
- Spring Data JPA
- Thymeleaf
- MySQL
- OpenFeign
- OAuth2 Client
- JavaMail
- Lombok
- Bootstrap
- jQuery

## Cấu trúc dự án

```text
src/main/java/.../controllers   Controller MVC và API
src/main/java/.../services      Xử lý nghiệp vụ
src/main/java/.../entities      Entity JPA
src/main/java/.../repositories  Tầng truy cập dữ liệu
src/main/java/.../utils         Bảo mật và tiện ích hạ tầng
src/main/resources/templates    Giao diện Thymeleaf
src/main/resources/static       CSS, JS và tài nguyên tĩnh
src/main/resources/application.yml
src/main/resources/data.sql     Script dữ liệu mẫu chạy thủ công
uploads/                       Ảnh upload runtime
```

## Các module chính

- Xác thực và quản lý tài khoản người dùng
- Danh mục sách và trang chi tiết sản phẩm
- Giỏ hàng và checkout
- Quản lý địa chỉ nhận hàng
- Quản lý vòng đời đơn hàng
- Engine voucher và giảm giá
- Dashboard thống kê quản trị
- Tích hợp thanh toán và vận chuyển

## Yêu cầu môi trường

Trước khi chạy dự án, cần có:

- JDK 25
- Maven 3.9+ hoặc Maven Wrapper đi kèm
- MySQL 8+
- Một tài khoản SMTP để gửi email
- Tùy chọn:
  - Google OAuth credentials
  - MoMo sandbox hoặc production credentials
  - GHN API credentials

## Cấu hình

Ứng dụng đọc cấu hình từ `src/main/resources/application.yml` và có thể nạp thêm biến môi trường từ file `.env` ở thư mục gốc.

Hãy copy `.env.example` thành `.env`, sau đó thay các giá trị mẫu bằng thông tin cấu hình của bạn:

```env
# Database
DB_URL=jdbc:mysql://localhost:3306/bookstore
DB_USERNAME=root
DB_PASSWORD=your_password

# App
SERVER_PORT=8080
APP_BASE_URL=http://localhost:8080
APP_ALLOWED_ORIGINS=http://localhost:8080

# JWT
JWT_ISSUER=giuaky_buithanhthien_3028
JWT_VALID_DURATION=3600
JWT_SIGNER_KEY=replace_with_a_64+_character_secret_key

# Mail
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your_email@gmail.com
MAIL_PASSWORD=your_app_password
MAIL_SMTP_AUTH=true
MAIL_SMTP_STARTTLS=true

# Google OAuth2
GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=

# MoMo
MOMO_PARTNER_CODE=
MOMO_ACCESS_KEY=
MOMO_SECRET_KEY=
MOMO_RETURN_URL=http://localhost:8080/api/momo/return
MOMO_IPN_URL=http://localhost:8080/api/momo/ipn-handler
MOMO_ENDPOINT=https://payment.momo.vn/v2/gateway/api/
MOMO_REQUEST_TYPE=captureWallet

# GHN
GHN_TOKEN=
GHN_API_BASE_URL=https://online-gateway.ghn.vn
GHN_SHOP_ID=
GHN_SHOP_PROVINCE_ID=
GHN_SHOP_DISTRICT_ID=
GHN_FROM_WARD_CODE=
GHN_SERVICE_ID=0
GHN_SERVICE_TYPE_ID=2
GHN_DEFAULT_WEIGHT=500
GHN_DEFAULT_LENGTH=20
GHN_DEFAULT_WIDTH=15
GHN_DEFAULT_HEIGHT=10
GHN_WEIGHT_PER_ITEM=300
GHN_FALLBACK_ON_ERROR=true

# Shipping rules
CHECKOUT_FREE_SHIPPING_THRESHOLD=500000
CHECKOUT_DEFAULT_SHIPPING_FEE=35000
CHECKOUT_MAIN_CITY_SHIPPING_FEE=25000
CHECKOUT_MAIN_CITIES=ho chi minh,ha noi
CHECKOUT_SAME_DISTRICT_SHIPPING_FEE=15000
CHECKOUT_SAME_PROVINCE_SHIPPING_FEE=25000
CHECKOUT_OTHER_PROVINCE_SHIPPING_FEE=35000
```

## Thiết lập cơ sở dữ liệu

1. Tạo database MySQL tên `bookstore`.
2. Cập nhật thông tin kết nối trong `.env`.
3. Chạy ứng dụng. Hibernate đang được cấu hình:

```yaml
spring.jpa.hibernate.ddl-auto=update
```

Ứng dụng sẽ tự tạo hoặc cập nhật bảng dựa trên entity hiện có.

### Dữ liệu mẫu

Repo có file `src/main/resources/data.sql`, nhưng nên xem đây là script khởi tạo thủ công, không phải seed tự động luôn chạy khi start app.

Nếu muốn nạp dữ liệu mẫu:

- Kiểm tra lại `data.sql` trước khi chạy
- Chạy thủ công trong MySQL sau khi xác nhận phù hợp với môi trường và encoding của bạn

Tài khoản mẫu trong script:

- Admin: `admin` / `admin123`
- User: `user` / `user123`

## Cách chạy

### Dùng Maven Wrapper

```bash
./mvnw spring-boot:run
```

Trên Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

### Dùng Maven

```bash
mvn spring-boot:run
```

Sau khi chạy, ứng dụng mặc định có tại:

```text
http://localhost:8080
```

## Route quan trọng

### Public

- `/`
- `/login`
- `/register`
- `/forgot-password`
- `/reset-password`

### Người dùng

- `/books`
- `/books/{id}`
- `/cart`
- `/cart/checkout`
- `/orders`
- `/addresses`
- `/account/settings`

### Quản trị

- `/admin`
- `/admin/dashboard`
- `/admin/books`
- `/admin/categories`
- `/admin/orders`
- `/admin/vouchers`

### API

- `/auth/token`
- `/api/v1/books`
- `/api/landing/content`
- `/api/landing/search-suggest`
- `/api/admin/dashboard`
- `/api/admin/orders`
- `/api/momo/*`

## Điểm đáng chú ý trong nghiệp vụ

- Sách được ẩn mềm bằng cờ `active`
- Ảnh upload được lưu cục bộ trong thư mục `uploads` và truy cập qua `/uploads/**`
- Voucher được kiểm tra theo:
  - thời gian hiệu lực
  - giá trị đơn tối thiểu
  - giới hạn tổng lượt dùng
  - giới hạn theo từng người dùng
- Phí vận chuyển được tính qua GHN nếu có cấu hình hợp lệ, nếu không sẽ fallback theo rule nội bộ
- Callback MoMo sẽ cập nhật trạng thái thanh toán, trạng thái đơn hàng, đồng thời xử lý hoàn voucher hoặc hoàn kho khi cần
- Chuyển trạng thái đơn hàng bị giới hạn bởi rule nghiệp vụ ở tầng service

## Bảo mật

- Spring Security với phân quyền theo vai trò
- Vai trò:
  - `ADMIN`
  - `USER`
- JWT authentication filter cho route bảo vệ
- Hỗ trợ đăng nhập Google OAuth2
- Mật khẩu được mã hóa bằng BCrypt

## Kiểm thử

Dự án hiện có test context cơ bản của Spring Boot:

- `src/test/java/.../GiuakyBuithanhthien3028ApplicationTests.java`

Chạy test bằng:

```bash
./mvnw test
```

## Lưu ý khi public repo

- Không commit secret thật lên GitHub
- Hãy dùng `.env.example` làm file mẫu cấu hình
- Thư mục `uploads` là dữ liệu runtime, không nên commit
- Một số tính năng cần credential hợp lệ mới hoạt động:
  - Google login
  - MoMo payment
  - GHN shipping
  - SMTP email

## Hướng phát triển thêm

- Bổ sung test cho service và controller
- Thêm Docker để setup nhanh hơn
- Mở rộng phân trang và lọc cho các module admin khác
- Bổ sung Swagger/OpenAPI
- Tăng cường logging và monitoring
- Viết thêm tài liệu triển khai production

## Tác giả

**Bùi Thanh Thiên**

## License

Hiện tại dự án chưa có file license riêng.
