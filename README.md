# LedgerPay

A small **Razorpay-like payment and settlement platform** built with Java and Spring Boot.
Customers pay merchants, money moves safely through a **double-entry ledger**, and merchants get paid out daily.

> 💡 **Simulated money only.** There's no real bank or UPI connection; it's a learning and portfolio project.
> 🚧 **Work in progress.** It's being built phase by phase (see [Progress](#progress)).

---

## What it will do

- **Wallet + UPI-ID transfers** with a **double-entry ledger** (every debit has a matching credit)
- **Idempotency keys**, so a double-click or network retry never charges twice
- **Safe concurrent payments** with optimistic locking (JPA `@Version`) and a multithreaded load test
- **Daily settlement + reconciliation** using JDBC batch, benchmarked against plain JPA
- **Refunds** (full/partial), **merchant webhooks** (HMAC-signed, auto-retry), **fraud rules**
- **Customer / Merchant / Admin roles** with Spring Security + JWT
- **React + TypeScript + Tailwind** UI: wallet, checkout page, merchant analytics, admin panel
- **Swagger** API docs, plus **JUnit 5 + Mockito** tests

## Tech stack

| Layer | Tech |
|---|---|
| Backend | Java 17, Spring Boot 4.2, Spring MVC, Spring Security, JWT (jjwt), Hibernate/JPA, JDBC |
| Database | MySQL 8 |
| Build & test | Maven, JUnit 5, Mockito |
| API docs | Swagger (springdoc-openapi) |
| Frontend | React, TypeScript, Vite, Tailwind *(planned)* |
| DevOps | Docker, docker-compose, Jenkins, AWS EC2 + RDS *(planned)* |
| Tools | Postman, k6, Git/GitHub |

---

## Run the backend locally

### 1. Requirements
- JDK 17
- MySQL 8
- Maven 3.9+ (or use the included Maven Wrapper `mvnw`)

### 2. Create the database and app user
```sql
CREATE DATABASE ledgerpay CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'ledgerpay_app'@'localhost' IDENTIFIED BY 'choose_a_password';
GRANT ALL PRIVILEGES ON ledgerpay.* TO 'ledgerpay_app'@'localhost';
```

### 3. Add your secrets
Copy the example file and put your own password in it:
```bash
cd backend
cp .env.example .env
```
`.env` is in `.gitignore`, so it's never committed.

### 4. Start the app
```bash
mvn spring-boot:run
```

### 5. Check that it's running
Open `http://localhost:8080/actuator/health`. It should return `"status": "UP"`, including `"db": "UP"`.

### 6. Explore the API
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Ping:** `GET http://localhost:8080/api/v1/ping`
- Errors always come back as the same JSON shape (`status`, `error`, `message`, `path`, `correlationId`).
- Every response has an `X-Correlation-Id` header. Logs go to the console and, as JSON, to `backend/logs/ledgerpay.log`.
- `POST /api/v1/transfers`, `POST /api/v1/orders/{id}/pay` and `POST /api/v1/payments/{id}/refunds` need an `Idempotency-Key` header (a new UUID for each new payment, the same one for a retry).
- **Payment flow:** a merchant onboards (`POST /merchants/onboard`) and creates an order (`POST /orders`, valid for 15 minutes); a customer pays it with their UPI PIN (`POST /orders/{id}/pay`). For ₹500, the merchant's pending account gets ₹490 and LedgerPay keeps a 2% fee of ₹10.
- **Refunds:** the merchant gives back all or part of a payment (`POST /payments/{id}/refunds`), never more than was paid. LedgerPay returns its share of the fee.

### 7. Run the tests
The tests use their own database, so they never touch your real data (its tables are recreated on every run). Create it once:
```sql
CREATE DATABASE ledgerpay_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
GRANT ALL PRIVILEGES ON ledgerpay_test.* TO 'ledgerpay_app'@'localhost';
```
Then, in `backend/`:
```bash
mvn test
```
- **`ConcurrentTransferTest`**: 1,000 transfers with 50 threads, then every balance is checked against the ledger. A transfer may be refused with "account busy" (409), but no balance may ever be wrong.
- **`ConcurrentTopUpTest`**: 1,000 parallel top-ups by 50 customers who share one system account; at least 95% must succeed, and every rupee must be in the right wallet.
- **`IdempotentTransferTest`**: 50 requests at the same moment with the same `Idempotency-Key` charge only once.
- **`PaymentTest`**: fee split and rounding, 20 customers paying the same order at once (only one succeeds), expired orders, failed payments.
- **`RefundTest`**: full and partial refunds, 10 parallel refunds that together are too much (only the allowed ones succeed), fee rounding over 100 tiny refunds, refunds while 40 customers pay the same shop.

---

## Design docs

- 🗂️ [ER diagram](docs/er-diagram.png): 14 tables ([DBML source](docs/er-diagram.dbml))
- 🔄 [Payment & order states](docs/payment-states.md)
- 📋 [API list](docs/API_LIST.md): 33 planned endpoints with roles and error codes

## Project structure

```
ledgerpay/
├── backend/     Spring Boot app (Maven)
├── docs/        ER diagram, payment states, API list
├── frontend/    React app (planned)
└── ...          docker-compose.yml, Jenkinsfile, load-tests/ (planned)
```

## Progress

- [x] Phase 0: Setup (Spring Boot + MySQL connected, health check UP)
- [x] Phase 1: Requirements & DB design (ER diagram, payment states, API list)
- [x] Phase 2: Backend foundation (layers, DTO validation, global error handling, Swagger UI, JPA auditing, JSON logs with correlation IDs)
- [x] Phase 3: Auth & roles (register, login with JWT + rotating refresh tokens, logout, role-based access, CORS)
- [x] Phase 4: Wallet & double-entry ledger (wallets, system accounts, top-up, UPI PIN, P2P transfers, paged history, ledger health check)
- [x] Phase 5: Concurrency & idempotency (optimistic locking with `@Version` + retry, `Idempotency-Key` on transfers, multithreaded tests)
- [x] Phase 6: Merchants & payments (onboarding, orders with a 15-minute expiry, pay with PIN + `Idempotency-Key`, 2% fee split, atomic updates for busy accounts)
- [x] Phase 7: Refunds (full and partial, over-refund protection, fee share returned, `Idempotency-Key`)
- [ ] Phases 8–17: Webhooks, fraud, settlement, admin, tests, frontend, Docker, CI/CD, AWS

---

**Author:** Vikrant Abhang ([@vicky3741](https://github.com/vicky3741))
