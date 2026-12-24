# Gift Card Shop: Project 1 (Trần Phúc Thái, 202416603)

A gift card / game top-up e-commerce shop. It has:

| Folder | What it is |
|---|---|
| [`backend/`](backend) | Spring Boot 4 REST API (JWT auth, cart, orders, VNPay/mock payment, admin analytics). Improved version of the team backend from [Cuongverse/ecommerce-and-order-management-web (develop)](https://github.com/Cuongverse/ecommerce-and-order-management-web/tree/develop), snapshot `c44ec9a` |
| [`frontend/`](frontend) | Storefront + admin portal (HTML/CSS/JS) that talks to the backend |
| [`demo/`](demo) | Frontend-only demo (no backend, data in localStorage) |
| [`database/`](database) | MySQL Workbench ERD (`SQL.mwb`) and executable MySQL 8 DDL ([`schema.sql`](database/schema.sql)) |
| [`postman/`](postman) | Postman collection [`GiftcardShop.postman_collection.json`](postman/GiftcardShop.postman_collection.json) |
| [`scripts/smoke-test.sh`](scripts/smoke-test.sh) | End-to-end API check (curl + jq) |

---

## Quick start: backend demo (no MySQL needed)

The **demo profile** runs the real backend on an in-memory H2 database. The data is pre-seeded and payment is mocked. The backend also serves the frontend, so everything is on one address.

**Windows:** double-click `run-demo.bat`
**macOS/Linux:** `./run-demo.sh`
**IntelliJ:** open `backend/pom.xml` → run configuration **Backend (demo)**

Then open:

| URL | What |
|---|---|
| http://localhost:5432/site.html | Homepage (Deals, Featured Cards, Digital Services, Vietnam E-Vouchers) |
| http://localhost:5432/Catalog.html | Full Catalog with search, category/platform/region/price filters & sorting |
| http://localhost:5432/Payment.html | VietQR & MoMo QR Payment screen (reached automatically from Digital Checkout) |
| http://localhost:5432/Wallet.html | Store Wallet balance, QR top-up, and transaction ledger |
| http://localhost:5432/Profile.html | Customer Profile, Gift Card Key Vault & Persistent Wishlist |
| http://localhost:5432/Guide.html | Platform Redemption Guides & FAQ |
| http://localhost:5432/Admin.html | Admin Portal (Analytics, Digital Orders, Products, Promo Coupons) |
| http://localhost:5432/swagger-ui.html | Interactive Swagger / OpenAPI docs |
| http://localhost:5432/h2-console | Demo database (JDBC `jdbc:h2:mem:giftcard`, user `sa`, no password) |

Demo accounts & promo codes:

| Role | Email | Password | Notes |
|---|---|---|---|
| Customer | `user@giftcard.com` | `user123` | Starts with `1,500,000₫` demo Store Wallet balance |
| Admin | `admin@giftcard.com` | `admin123` | Full Dashboard, Orders, Products, and Coupons management |

Seeded promo codes: `WELCOME10` (-10%, max 200k), `GAMER50K` (-50k from 300k), `FLASH15` (-15% from 500k).

Demo data resets every time the app restarts. Checkout uses **Instant Digital Delivery** (no shipping address or COD) and transitions to a live **VietQR / MoMo QR** screen (or 1-click **Store Wallet** checkout) that unlocks gift card redemption codes immediately upon confirmation.

---

## Full setup (real MySQL): what you need on your computer

| # | Tool | Notes |
|---|---|---|
| 1 | **JDK 17+** | The project targets Java 17. JDK 17 or 21 (LTS) is recommended. Newer JDKs also work, but then IntelliJ must be up to date. In IntelliJ: *File → Project Structure → SDK*. |
| 2 | **Git** | To clone this repo |
| 3 | **Maven** | *Nothing to install.* Use the included wrapper `mvnw` / `mvnw.cmd` |
| 4 | **MySQL 8** + MySQL Workbench | The service must be running on port 3306 |
| 5 | **IntelliJ IDEA** | Open `backend/pom.xml` as a project |
| 6 | **Postman** | Import `postman/GiftcardShop.postman_collection.json` |
| 7 | Docker Desktop *(optional)* | `docker compose up --build` runs MySQL + backend |
| 8 | Node.js 20+ *(optional)* | Only needed to run the `demo/` tests |

### Steps

1. **Create the database** (MySQL Workbench or the `mysql` CLI):
   ```bash
   mysql -u root -p < database/schema.sql
   ```
   *(Or run `CREATE DATABASE giftcard_shop CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;` — Hibernate also creates/updates tables automatically via `ddl-auto=update`.)*
2. **Add your password locally (never commit it):**
   copy `backend/src/main/resources/application-local.properties.example` → `application-local.properties` in the same folder and fill in `spring.datasource.password`.
   The file is git-ignored. Alternatively, set env vars `MYSQL_USER` / `MYSQL_PASSWORD`.
3. **Run:** `run-dev.bat` (Windows), `PROFILE=dev ./run-demo.sh`, or the IntelliJ config **Backend (dev - MySQL)**.
4. Open http://localhost:5432/site.html. The demo accounts above are seeded into MySQL too.

### Configuration reference (env var → property)

| Env var | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev` = MySQL, `demo` = H2 + mock payment |
| `PORT` | `5432` | HTTP port |
| `DATABASE_URL`, `MYSQL_USER`, `MYSQL_PASSWORD` | local `giftcard_shop`, `root`, *(empty)* | MySQL connection |
| `JWT_SECRET` | dev-only value | JWT signing key (≥ 32 chars). **Set this outside local dev.** |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:*,http://127.0.0.1:*,null` | Frontend origins allowed to call the API |
| `FRONTEND_DIR` | `../frontend` | Static frontend served by the backend |
| `PAYMENT_MODE` | `mock` | `mock` or `vnpay` |
| `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` | *(empty)* | VNPay sandbox credentials (from sandbox.vnpayment.vn) |

---

## Testing

```bash
cd backend && ./mvnw test           # unit/integration tests (H2)
scripts/smoke-test.sh               # end-to-end API flow against a running backend
npx newman run postman/GiftcardShop.postman_collection.json   # or use Postman's Collection Runner
```

---

## What was improved over the original backend

The backend in [`backend/`](backend) started as a copy of the team repo (the original repo is not modified). Changes:

- **No secrets in code:** the DB password, JWT secret and VNPay keys moved to env vars / git-ignored `application-local.properties`.
- **Profiles:** `dev` (MySQL) and `demo` (H2 in-memory, seeded, mock payment, H2 console).
- **Gift card domain fields & code delivery:** added `platform` and `region` metadata to products (and Admin/product detail pages) and automatic, idempotent redemption code delivery (`OrderItem.deliveredCodes` / `redemptionCodes`) when an order is paid or confirmed — rendered with a copy button on `Orders.html`.
- **Executable MySQL schema:** generated [`database/schema.sql`](database/schema.sql) matching the JPA entities alongside [`database/SQL.mwb`](database/SQL.mwb).
- **Mock payment mode:** the checkout → payment → result flow works without VNPay credentials. Links are HMAC-signed, so they can't be forged.
- **VNPay:** signature verification moved into the service. The return URL and frontend URL are configurable (no more hardcoded `127.0.0.1:5500/src_front`).
- **Security:** CORS uses an explicit origin list instead of `*` with credentials. Invalid/expired tokens return **401** (they used to cause a 500). Unauthenticated → 401 JSON, forbidden → 403 JSON.
- **Swagger UI works:** springdoc upgraded 2.5 → 3.x (2.x doesn't support Spring Boot 4).
- **The backend serves the frontend:** one URL, no Live Server and no CORS issues.
- **Seed data uses the real product images** from `frontend/product_images`.
- Launchers for Windows/macOS/Linux, IntelliJ run configs, Dockerfile + `docker-compose.yml`, a Postman collection covering the whole flow, and an API smoke test.
- Small fixes: `CategoryRepostiory` → `CategoryRepository`, SQL logging off by default, explicit OSIV setting.

## Frontend-only demonstration

See [`demo/README.md`](demo/README.md): download, extract, open `demo/index.html`.
