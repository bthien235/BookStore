# Bookstore Web Application

A full-stack bookstore web application built with Spring Boot, Thymeleaf, Spring Security, and MySQL. The project includes a customer-facing shopping flow, an admin management area, voucher support, shipping fee calculation, and MoMo payment integration.

## Overview

This project was developed as a Java web application for managing and selling books online. It supports both customer and administrator workflows:

- Customers can browse books, search and filter the catalog, manage a cart, checkout, place orders, manage addresses, and update account settings.
- Administrators can manage books, categories, orders, vouchers, and dashboard analytics.

## Key Features

### Customer Features

- User registration and login
- JWT-based login flow with token stored in cookie
- Google OAuth2 login
- Forgot password and reset password via email
- Account settings:
  - Update phone number
  - Change password
  - Change email with OTP verification
- Browse books with:
  - Search
  - Category filtering
  - Price filtering
  - Stock-state filtering
  - Sorting
- Book detail page with related books
- Search suggestions on landing and catalog pages
- Shopping cart management
- Buy-now flow from product list and detail page
- Checkout with:
  - Shipping address selection
  - Voucher code application
  - Shipping fee calculation
  - Cash on delivery
  - MoMo payment
- Order history and order detail
- User-side order cancellation

### Admin Features

- Admin dashboard with:
  - Revenue metrics
  - Order metrics
  - Top-selling books
  - Top customers
  - Date-range filtering
- Book management:
  - Create, update, soft delete
  - Upload cover image or use image URL
- Category management
- Order management with status transitions:
  - `PENDING`
  - `CONFIRMED`
  - `PROCESSING`
  - `SHIPPING`
  - `DELIVERED`
  - `CANCELED`
- Voucher management:
  - Percentage or fixed amount discount
  - Usage limit
  - Per-user limit
  - Active/inactive toggle
- Admin JSON APIs for dashboard and order listing

### Integrations

- MoMo payment gateway
- GHN location and shipping fee API
- SMTP email sending for password reset and OTP flows

## Tech Stack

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

## Project Structure

```text
src/main/java/.../controllers   MVC and API controllers
src/main/java/.../services      Business logic
src/main/java/.../entities      JPA entities
src/main/java/.../repositories  Data access layer
src/main/java/.../utils         Security and infrastructure helpers
src/main/resources/templates    Thymeleaf views
src/main/resources/static       CSS, JS, images, client assets
src/main/resources/application.yml
src/main/resources/data.sql     Optional manual sample data script
docs-api/GHN-API               Local notes for GHN API usage
uploads/                       Runtime uploaded book images
```

## Main Modules

- Authentication and user account management
- Book catalog and product detail
- Cart and checkout
- Address management
- Order lifecycle management
- Voucher and discount engine
- Admin dashboard analytics
- Payment and shipping integrations

## Prerequisites

Before running the project, make sure you have:

- JDK 25
- Maven 3.9+ or the included Maven Wrapper
- MySQL 8+
- A configured SMTP account for sending emails
- Optional:
  - Google OAuth credentials
  - MoMo sandbox or production credentials
  - GHN API credentials

## Configuration

The application reads configuration from `src/main/resources/application.yml` and optionally from a local `.env` file at the project root.

Start by copying `.env.example` to `.env`, then replace the placeholder values with your own credentials:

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

# Google OAuth2 (optional)
GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=

# MoMo (optional)
MOMO_PARTNER_CODE=
MOMO_ACCESS_KEY=
MOMO_SECRET_KEY=
MOMO_RETURN_URL=http://localhost:8080/api/momo/return
MOMO_IPN_URL=http://localhost:8080/api/momo/ipn-handler
MOMO_ENDPOINT=https://payment.momo.vn/v2/gateway/api/
MOMO_REQUEST_TYPE=captureWallet

# GHN (optional)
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

# Checkout shipping fallback rules
CHECKOUT_FREE_SHIPPING_THRESHOLD=500000
CHECKOUT_DEFAULT_SHIPPING_FEE=35000
CHECKOUT_MAIN_CITY_SHIPPING_FEE=25000
CHECKOUT_MAIN_CITIES=ho chi minh,ha noi
CHECKOUT_SAME_DISTRICT_SHIPPING_FEE=15000
CHECKOUT_SAME_PROVINCE_SHIPPING_FEE=25000
CHECKOUT_OTHER_PROVINCE_SHIPPING_FEE=35000
```

## Database Setup

1. Create a MySQL database named `bookstore`.
2. Update your `.env` file with the correct database credentials.
3. Start the application. Hibernate is configured with:

```yaml
spring.jpa.hibernate.ddl-auto=update
```

This will create or update tables automatically based on the entity model.

### Optional Sample Data

The repository includes `src/main/resources/data.sql`, but it should be treated as a manual initialization script, not as guaranteed automatic seed data for MySQL.

If you want sample categories, books, roles, and demo users:

- Review and adjust `data.sql` before executing it.
- Run it manually in MySQL after confirming the SQL matches your environment and encoding settings.

Sample accounts included in the script:

- Admin: `admin` / `admin123`
- User: `user` / `user123`

## How to Run

### Using Maven Wrapper

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

### Using Maven

```bash
mvn spring-boot:run
```

The application will start at:

```text
http://localhost:8080
```

## Important Routes

### Public

- `/`
- `/login`
- `/register`
- `/forgot-password`
- `/reset-password`

### User

- `/books`
- `/books/{id}`
- `/cart`
- `/cart/checkout`
- `/orders`
- `/addresses`
- `/account/settings`

### Admin

- `/admin`
- `/admin/dashboard`
- `/admin/books`
- `/admin/categories`
- `/admin/orders`
- `/admin/vouchers`

### APIs

- `/auth/token`
- `/api/v1/books`
- `/api/landing/content`
- `/api/landing/search-suggest`
- `/api/admin/dashboard`
- `/api/admin/orders`
- `/api/momo/*`

## Business Logic Highlights

- Soft delete is used for books via the `active` flag.
- Uploaded book images are stored in a local `uploads` directory and exposed through `/uploads/**`.
- Voucher usage is validated by:
  - activation period
  - minimum order value
  - total usage limit
  - per-user usage limit
- Shipping fees are calculated using GHN when available, with local fallback rules when configured.
- MoMo payment callbacks update payment status and order status, and can release voucher usage or restore stock when necessary.
- Order state transitions are restricted by explicit business rules in the service layer.

## Security

- Spring Security with role-based authorization
- Roles:
  - `ADMIN`
  - `USER`
- JWT authentication filter for protected routes
- OAuth2 login support for Google accounts
- Password hashing with BCrypt

## Testing

The project currently contains a minimal Spring Boot context test:

- `src/test/java/.../GiuakyBuithanhthien3028ApplicationTests.java`

You can run tests with:

```bash
./mvnw test
```

## Notes

- Do not commit real secrets to GitHub. Replace all credentials in `.env` with your own values before publishing.
- If you upload images through the admin panel, remember that the `uploads` directory is generated at runtime and may need special handling in deployment.
- Some external features depend on valid third-party credentials:
  - Google login
  - MoMo payment
  - GHN shipping data and fee calculation
  - SMTP email delivery

## Future Improvements

- Add more automated tests for services and controllers
- Add Docker support for easier local setup
- Add pagination and filtering to more admin modules
- Add API documentation with Swagger/OpenAPI
- Improve audit logging and monitoring
- Add deployment guide for cloud hosting

## Author

**Bui Thanh Thien**

## License

This project currently does not include a license file.
