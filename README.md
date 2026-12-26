# Gift Card Shop (Project 1 - IT3150)

Student: Trần Phúc Thái (202416603) - HUST  
Web application for selling digital game gift cards, subscription cards, and e-vouchers.

## Tech stack

- Backend: Java 17, Spring Boot 4.1.3, Spring Security (JWT), Spring Data JPA
- Database: MySQL 8
- Frontend: HTML, CSS, JavaScript (served directly by Spring Boot on port 5432)
- API docs & testing: Swagger UI (`/swagger-ui.html`), Postman, JUnit 5

## Project layout

- `backend/` - Spring Boot REST API (auth, catalog, cart, checkout, QR/VNPay payment, wallet, coupons, wishlist, admin)
- `frontend/` - Storefront and admin pages (`site.html`, `Catalog.html`, `Payment.html`, `Wallet.html`, `Profile.html`, `Guide.html`, `Admin.html`)
- `database/` - MySQL schema (`schema.sql`) and Workbench ERD (`SQL.mwb`)
- `postman/` - Postman collection (`GiftcardShop.postman_collection.json`) for testing all endpoints
- `docs/` - Project report (LaTeX/PDF) and presentation slides
- `scripts/` - End-to-end API smoke test script

## Requirements

- JDK 17+
- MySQL 8 running locally on port `3306`
- Maven wrapper (`mvnw.cmd` / `./mvnw`) is included, so Maven does not need to be installed separately

## Running locally

1. Create the database in MySQL (or import the full schema):
   ```bash
   mysql -u root -p < database/schema.sql
   ```
   Hibernate is set to `ddl-auto=update`, so creating an empty `giftcard_shop` database also works.

2. Copy `backend/src/main/resources/application-local.properties.example` to `backend/src/main/resources/application-local.properties` and set your MySQL username/password:
   ```properties
   spring.datasource.username=root
   spring.datasource.password=your_password
   ```
   `application-local.properties` is listed in `.gitignore`.

3. Start the server:
   - Windows: run `run-dev.bat`
   - macOS / Linux / Git Bash: run `./run-dev.sh`
   - IntelliJ IDEA: open `backend/pom.xml` and run `Backend (dev - MySQL)`
   - Docker: `docker compose up --build`

4. Open in browser:
   - Storefront: `http://localhost:5432/site.html`
   - Catalog: `http://localhost:5432/Catalog.html`
   - Admin panel: `http://localhost:5432/Admin.html`
   - Swagger UI: `http://localhost:5432/swagger-ui.html`

## Default test accounts & coupons

Seeded automatically on first startup:

| Role | Email | Password |
|---|---|---|
| Customer | `user@giftcard.com` | `user123` |
| Admin | `admin@giftcard.com` | `admin123` |

Sample promo codes: `WELCOME10` (10% off, max 200k), `GAMER50K` (50k off orders from 300k), `FLASH15` (15% off orders from 500k).

## Environment variables

All defaults work for local development; override these when deploying:

| Variable | Default | Notes |
|---|---|---|
| `PORT` | `5432` | Server port |
| `DATABASE_URL` | `jdbc:mysql://localhost:3306/giftcard_shop?...` | MySQL JDBC URL |
| `MYSQL_USER` / `MYSQL_PASSWORD` | `root` / *(empty)* | Database credentials |
| `JWT_SECRET` | local dev key | At least 32 characters |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:*,http://127.0.0.1:*,null` | Allowed frontend origins |
| `PAYMENT_MODE` | `mock` | `mock` (local QR callback) or `vnpay` |
| `VNPAY_TMN_CODE` / `VNPAY_HASH_SECRET` | *(empty)* | Required only when `PAYMENT_MODE=vnpay` |

## Testing

```bash
cd backend
./mvnw test
```

For manual/automated API testing, import `postman/GiftcardShop.postman_collection.json` into Postman (with the backend running on `http://localhost:5432`) and click **Run collection**.

## Notes

The backend structure was adapted from `Cuongverse/ecommerce-and-order-management-web` and reworked for digital gift cards (instant digital checkout, automatic redemption code generation, wallet balance, coupons, wishlist, and QR/VNPay payment handling).
