# CLAUDE.md — LedgerPay (Project 1 of 2)

> This file is the full context for this project. Read it fully at the start of every session.
> Then check the **Progress Tracker** at the bottom and continue from the current phase.

---

## 0. Who I am & how to work with me

- I'm **Vicky (Vikrant Abhang)**, final-year B.Tech CSIT student, RIT (Rajarambapu Institute of Technology). GitHub: `vicky3741`.
- Background: AI/ML + full stack. Goal: one strong **"Full Stack Java Developer"** resume for fresher jobs/internships.
- **I build this project myself. You (Claude) are my guide/mentor.**

### Working rules (always follow)
1. **Strictly phase-by-phase.** Finish one phase → wait. **Never move to the next phase until I say "continue" / "next phase".**
2. Inside a phase, go **step by step** (small steps). For each step:
   - What we're doing + **why** (in simple words)
   - Exact commands / file paths / code
   - How to test it (Postman request, test, or command) and expected output
3. **Explain in a simple way.** Short, clear, no jargon without a 1-line meaning.
4. **Stick to the plan in this file.** Don't add new tech/features unless I agree. If you think a change is needed, suggest it and wait.
5. Only write/edit files when I ask, or when the step clearly needs it — and tell me what each file does.
6. At the end of each phase: quick recap of what I learned + **3 likely interview questions** on that phase with short answers.
7. After each phase: remind me to **git commit** (message format: `phase-N: short description`) and update the Progress Tracker below.
8. **Never invent numbers.** Resume numbers come only from real measurements (see Metrics Log).

---

## 1. Big roadmap (before resume)

| # | Step | Status |
|---|---|---|
| 1 | Setup tools & accounts | ✅ |
| 2 | **LedgerPay** (this repo) — Java payment platform | ⬜ |
| 3 | **LogSense** (separate repo) — Node + AI log monitoring platform | ⬜ |
| 4 | Connect both: LedgerPay sends logs to LogSense; inject a failure, LogSense catches it | ⬜ |
| 5 | Measure real numbers, README, screenshots, demo video, live links | ⬜ |
| 6 | Certifications (real market value) | ⬜ |
| 7 | Final resume: "Full Stack Java Developer" (same style as my AIML resume) | ⬜ |

---

## 2. LedgerPay — what it is

**One line:** A small Razorpay-like platform. Customers pay merchants, money moves safely, merchants get paid out daily.

**Why it matters (resume/interview):** Payment correctness is a real fintech problem — idempotency, double-entry ledger, optimistic locking, concurrency. Java dominates fintech/banking; payment companies (Juspay, Razorpay, PhonePe) and service companies' banking projects ask exactly these topics.

**Role:** Solo. **Simulated money only** — no real bank/UPI integration (real payments need RBI approval).

### Main features
- Wallet + UPI-ID transfers with a **double-entry ledger** (every debit has a matching credit).
- **Idempotency keys** → no double charge on double-click / network retry.
- **Safe concurrent payments**: optimistic locking (JPA `@Version`) + multithreaded load test proving 0 balance errors.
- **Daily settlement + reconciliation** job using **JDBC batch**, benchmarked vs plain JPA.
- **Refunds** (full/partial), **merchant webhooks** (HMAC-signed, auto-retry), **fraud rules**.
- **Roles**: Customer / Merchant / Admin with **Spring Security + JWT**.
- **React + TypeScript + Tailwind** UI: customer wallet, checkout page, merchant analytics, admin panel.
- **Extras (agreed):** **JUnit 5 + Mockito** tests, **Swagger** API docs (springdoc-openapi).

### Tech stack (fixed)
Java 17, Spring Boot, Spring MVC, Spring Security, JWT (jjwt), Hibernate/JPA, JDBC (JdbcTemplate), Maven, MySQL 8, JUnit 5, Mockito, Swagger (springdoc), React, TypeScript, Vite, Tailwind, Axios, React Router, Recharts, Docker, docker-compose, Jenkins, AWS (EC2 + RDS), Postman, k6, Git/GitHub.

### Core Java topics this project must visibly use
OOP (layers, interfaces, custom exceptions), Collections (`ConcurrentHashMap`, `Deque` in fraud window), Exception Handling (custom exceptions + global handler), Multithreading (`ExecutorService`, `CountDownLatch`, parallel settlement, scheduled retries), JDBC (batch updates).

---

## 3. Fixed design rules

- **Money:** `BigDecimal` + MySQL `DECIMAL(19,2)`. **Never `double`/`float`.**
- **Ledger rule:** for every transaction, `SUM(debits) == SUM(credits)`.
- **Balance:** cached in `accounts.balance`, protected by `@Version` (optimistic lock) + retry (max 3).
- **Payment states:** `CREATED → SUCCESS | FAILED → PARTIALLY_REFUNDED | REFUNDED`. Orders expire after 15 min.
- **System accounts:** `BANK_CLEARING` (top-up source), `PLATFORM_FEES` (2% fee), `PAYOUT_CLEARING` (settlements).
- **Passwords & UPI PIN:** BCrypt hashed. Never store plain.
- **Secrets:** env variables only (`.env` in `.gitignore`). Never commit secrets.
- **Logs:** JSON logs (Logback) with a **correlation ID** per request (MDC) — needed later for LogSense.

---

## 4. Repo structure

```
ledgerpay/
├── CLAUDE.md
├── backend/                 # Spring Boot (Maven)
│   └── src/main/java/com/ledgerpay/
│       ├── config/          # Swagger, CORS, JPA auditing, scheduler config
│       ├── security/        # JWT util, JWT filter, SecurityConfig
│       ├── controller/      # REST controllers (Spring MVC)
│       ├── service/         # business logic
│       ├── repository/      # Spring Data JPA repos
│       ├── entity/          # JPA entities
│       ├── dto/             # request/response DTOs
│       ├── exception/       # custom exceptions + global handler
│       ├── ledger/          # double-entry posting logic
│       ├── webhook/         # webhook sender + retry
│       ├── fraud/           # fraud rules
│       ├── settlement/      # settlement + reconciliation + benchmark
│       └── scheduler/       # @Scheduled jobs
├── frontend/                # React + TS + Vite + Tailwind
├── load-tests/              # k6 scripts
├── postman/                 # exported collection + environment
├── docker-compose.yml
├── Jenkinsfile
└── README.md
```

---

## 5. Database design (tables)

| Table | Key columns |
|---|---|
| `users` | id, name, email (unique), password_hash, role (CUSTOMER/MERCHANT/ADMIN), upi_id (unique, e.g. `vicky@ledgerpay`), pin_hash, status (ACTIVE/FROZEN), created_at, updated_at |
| `accounts` | id, user_id (nullable for system accounts), type (WALLET/MERCHANT_PENDING/SYSTEM), code (for system accounts), balance DECIMAL(19,2), currency, **version** |
| `transactions` | id, type (TOPUP/TRANSFER/PAYMENT/REFUND/SETTLEMENT), status, amount, reference, idempotency_key, created_at |
| `ledger_entries` | id, transaction_id, account_id, direction (DEBIT/CREDIT), amount, created_at |
| `merchants` | id, user_id, business_name, webhook_url, webhook_secret, fee_percent (default 2.00), pending_account_id |
| `payment_orders` | id, merchant_id, amount, receipt, status, expires_at, created_at |
| `payments` | id, order_id, customer_id, transaction_id, amount, fee, status, refunded_amount |
| `refunds` | id, payment_id, amount, reason, transaction_id, status, created_at |
| `idempotency_keys` | key (PK), user_id, request_hash, response_body, status_code, created_at |
| `webhook_deliveries` | id, merchant_id, event_type, payload, attempt_count, next_retry_at, last_status_code, status (PENDING/DELIVERED/FAILED) |
| `settlements` | id, merchant_id, settlement_date, gross, refunds, fees, net_payout, status, transaction_id |
| `fraud_events` | id, user_id, rule (VELOCITY/AMOUNT_LIMIT/DAILY_LIMIT/NEW_ACCOUNT), details, action (FLAG/BLOCK), created_at |
| `refresh_tokens` | id, user_id, token_hash, expires_at, revoked |
| `audit_logs` | id, actor_id, action, target, details, created_at |

Indexes: `users.email`, `users.upi_id`, `ledger_entries.transaction_id`, `ledger_entries.account_id`, `payments.order_id`, `webhook_deliveries(status, next_retry_at)`.

---

## 6. API list (~32 endpoints, all under `/api/v1`)

| Group | Endpoints |
|---|---|
| Auth (4) | `POST /auth/register`, `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout` |
| Wallet (5) | `GET /me`, `GET /wallet/balance`, `POST /wallet/topup`, `POST /wallet/pin`, `GET /wallet/transactions?page=` |
| Transfer (2) | `POST /transfers` (Idempotency-Key header), `GET /transfers/{id}` |
| Merchant (5) | `POST /merchants/onboard`, `POST /orders`, `GET /orders/{id}`, `GET /merchants/payments`, `GET /merchants/analytics` |
| Payment (2) | `POST /orders/{id}/pay` (PIN + Idempotency-Key), `GET /payments/{id}` |
| Refund (2) | `POST /payments/{id}/refunds`, `GET /merchants/refunds` |
| Webhook (3) | `PUT /merchants/webhook`, `GET /merchants/webhook/deliveries`, `POST /webhook/deliveries/{id}/retry` |
| Settlement (3) | `POST /admin/settlements/run`, `GET /merchants/settlements`, `GET /admin/reconciliation` |
| Admin (6) | `GET /admin/users`, `PATCH /admin/users/{id}/status`, `GET /admin/fraud-events`, `GET /admin/ledger/health`, `GET /admin/stats`, `GET /admin/audit-logs` |

Plus a **mock merchant receiver** (`POST /mock-merchant/webhook`) for testing webhooks.

---

## 7. Build phases (do in order, one at a time)

### Phase 0 — Setup
- Install: JDK 17, IntelliJ IDEA Community, Maven, MySQL 8 + Workbench, Node 20 LTS, VS Code, Postman, Git, Docker Desktop, k6.
- Spring Initializr deps: Spring Web, Spring Data JPA, Spring Security, Validation, MySQL Driver, Lombok, Actuator, DevTools.
- Add manually: `jjwt` (api/impl/jackson), `springdoc-openapi-starter-webmvc-ui`. Tests via `spring-boot-starter-test` (JUnit 5 + Mockito).
- Create GitHub repo `ledgerpay`, `.gitignore`, `.env.example`.
- ✅ Done when: app starts, connects to MySQL, `/actuator/health` = UP.

### Phase 1 — Requirements & DB design (no code)
- Finalise tables (Section 5), ER diagram (dbdiagram.io), payment state diagram, API list (Section 6).
- ✅ Done when: ER diagram + API list saved in `docs/`.

### Phase 2 — Backend foundation
- Layered structure, `BaseEntity` (createdAt/updatedAt via JPA auditing), DTOs + `@Valid`.
- Global exception handler (`@RestControllerAdvice`) + custom exceptions: `InsufficientBalanceException`, `DuplicateRequestException`, `FraudBlockedException`, `ResourceNotFoundException`, `InvalidPinException`.
- Swagger UI at `/swagger-ui.html`.
- JSON logging (Logback) + correlation-ID filter (MDC, `X-Correlation-Id` header).
- ✅ Done when: test endpoint visible in Swagger and errors return clean JSON.

### Phase 3 — Auth & roles
- Register/login, BCrypt, JWT access token (15 min) + refresh token (7 days, hashed in DB), logout (revoke).
- Roles CUSTOMER/MERCHANT/ADMIN with `@PreAuthorize`; JWT filter; CORS; JSON 401/403.
- ✅ Done when: each role accesses only its APIs (Postman).

### Phase 4 — Wallet & double-entry ledger
- Auto-create wallet account + UPI ID on register; seed system accounts at startup.
- Set UPI PIN (BCrypt); verify PIN on payments/transfers.
- `LedgerService.post(transaction, entries)` → validates debits == credits before saving.
- Top-up: debit BANK_CLEARING → credit wallet. P2P transfer by UPI ID in one `@Transactional`.
- Paginated history.
- ✅ Done when: after any operation, total debits == total credits across the ledger.

### Phase 5 — Concurrency & idempotency ⭐ (core strength)
- `@Version` on accounts + retry on `ObjectOptimisticLockingFailureException` (max 3).
- Idempotency: `Idempotency-Key` header → if seen, return stored response; if same key with different body → 409.
- Concurrency test: JUnit + `ExecutorService` + `CountDownLatch`, 1,000 parallel transfers → verify balances + ledger invariant.
- Learn: race conditions, optimistic vs pessimistic locking, isolation levels.
- ✅ Done when: 1,000 parallel payments → 0 balance errors; duplicate key → single charge.

### Phase 6 — Merchants & payments
- Merchant onboarding (business name, fee %), merchant pending account.
- Create payment order (expires 15 min). Customer pays with PIN: debit customer, credit merchant pending (amount − fee), credit PLATFORM_FEES (fee).
- Payment status API.
- ✅ Done when: order → pay flow works and ledger stays balanced.

### Phase 7 — Refunds
- Full/partial refunds; total refunded ≤ paid amount; reverse ledger entries; update payment status.
- ✅ Done when: over-refund is rejected.

### Phase 8 — Webhooks with auto-retry
- On `payment.success` / `refund.created` → POST to merchant `webhook_url`, signed with **HMAC-SHA256** (`X-LedgerPay-Signature`).
- Retry backoff: 1 min → 5 min → 30 min → 2 h (max 5 attempts) via `@Scheduled` poller; log each attempt.
- Mock merchant receiver that verifies signature. Manual retry API.
- ✅ Done when: receiver off → on → event delivered later.

### Phase 9 — Fraud rules
- Velocity: > 5 payments/min/user → block 10 min (sliding window: `ConcurrentHashMap<Long, Deque<Instant>>`).
- Limits: single payment > ₹50,000 → flag; daily ₹1,00,000; new account (< 24 h) lower limit.
- Save every hit in `fraud_events`; admin can view.
- ✅ Done when: 6th payment in a minute is blocked.

### Phase 10 — Settlement, reconciliation, JDBC-vs-JPA benchmark
- Daily `@Scheduled` settlement (+ admin manual trigger): per merchant, net = payments − refunds − fees → move pending → PAYOUT_CLEARING, save `settlements`.
- Parallel merchants with `ExecutorService`.
- Reconciliation: ledger totals vs account balances, and vs simulated bank-statement CSV → mismatch report.
- Benchmark: seed 100k transactions; time JPA `saveAll` vs `JdbcTemplate.batchUpdate` (enable `rewriteBatchedStatements=true`). Record result in Metrics Log.
- ✅ Done when: real measured speed-up recorded.

### Phase 11 — Admin & analytics APIs
- Users list/search, freeze/unfreeze, fraud alerts, reconciliation report, ledger health, stats, audit logs.
- Merchant analytics: daily volume, success rate, refund rate, top customers (JPQL/native aggregation).

### Phase 12 — Testing
- JUnit 5 + Mockito unit tests: LedgerService, PaymentService, RefundService, IdempotencyService, FraudService, SettlementService.
- `@SpringBootTest` integration tests for main flows. Optional JaCoCo coverage.
- Export Postman collection + environment to `postman/`.
- ✅ Done when: `mvn test` all green.

### Phase 13 — Frontend (React + TS + Vite + Tailwind)
- Setup: React Router, Axios with JWT interceptor (auto-refresh), role-based protected routes, Recharts.
- Customer: login/register, balance, top-up, send money (UPI ID), history.
- Checkout: `/pay/:orderId` (Razorpay-style, PIN entry).
- Merchant: analytics charts, payments, refunds, settlements, webhook settings + delivery logs.
- Admin: users, freeze, fraud alerts, reconciliation, ledger health.
- Loading/error states, form validation.

### Phase 14 — Docker
- Multi-stage backend Dockerfile (Maven build → slim JRE). Frontend build served by nginx.
- `docker-compose.yml`: MySQL + backend + frontend.
- ✅ Done when: `docker compose up` runs everything.

### Phase 15 — Jenkins CI/CD
- Jenkins in Docker locally. `Jenkinsfile`: checkout → `mvn test` → build jar → docker build → push Docker Hub → deploy to EC2 via SSH.
- ✅ Done when: git push triggers pipeline and deploys.

### Phase 16 — AWS deploy
- **First: set AWS billing alarm.** EC2 (free tier) runs containers; RDS MySQL (free tier). Security groups, env vars for secrets.
- ✅ Done when: live link works on phone.

### Phase 17 — Measure & polish
- Measure: API count, concurrency result, JDBC speed-up, p95 latency (k6).
- README: architecture diagram, features, run steps, screenshots, Swagger link, test results. 2–3 min demo video.
- Draft resume bullets using only Metrics Log numbers.

---

## 8. Later: LogSense integration (Project 2 — do NOT build here)

- LogSense = separate Node.js + Express + MongoDB + PostgreSQL (Supabase, Prisma) + React TS + AI/ML log monitoring platform.
- LedgerPay will send its JSON logs to LogSense's **REST ingestion API** via a small **Logback HTTP appender** (the LogSense npm SDK is Node-only).
- So keep logs structured (JSON + correlation ID + service name `ledgerpay`) from Phase 2 onward.

---

## 9. Metrics Log (fill only with real measured values)

| Metric | Value | How measured | Date |
|---|---|---|---|
| Total REST APIs | | | |
| Parallel payments / balance errors | | JUnit concurrency test | |
| Settlement: JPA time vs JDBC batch time (100k rows) | | benchmark | |
| p95 API latency (payment endpoint) | | k6 | |
| Test count / coverage | | mvn test / JaCoCo | |
| Live URL | | | |

---

## 10. Progress Tracker (update after every phase)

- [x] Phase 0 — Setup
- [ ] Phase 1 — Requirements & DB design
- [ ] Phase 2 — Backend foundation
- [ ] Phase 3 — Auth & roles
- [ ] Phase 4 — Wallet & double-entry ledger
- [ ] Phase 5 — Concurrency & idempotency
- [ ] Phase 6 — Merchants & payments
- [ ] Phase 7 — Refunds
- [ ] Phase 8 — Webhooks
- [ ] Phase 9 — Fraud rules
- [ ] Phase 10 — Settlement & benchmark
- [ ] Phase 11 — Admin & analytics
- [ ] Phase 12 — Testing
- [ ] Phase 13 — Frontend
- [ ] Phase 14 — Docker
- [ ] Phase 15 — Jenkins
- [ ] Phase 16 — AWS deploy
- [ ] Phase 17 — Measure & polish

**Current phase:** Phase 1 (not started). Phase 0 is done; its last action is the first commit + push.

### Session notes
<!-- Add short notes here at the end of each session: what was done, any decisions, what's next -->

**2026-11-21: Phase 0 done**
- **Versions in use:** Java 17 (Eclipse Temurin 17.0.21), Maven 3.10.1 (`C:\tools`), Spring Boot **4.2.0** (Spring Security 7), MySQL 8.0.41 + Workbench 8.0.41, jjwt **0.13.0**, springdoc **3.2.1** (the version matched to Boot 4.2), Docker 29.9.3, k6 2.4.0, Node 24 / npm 11, Git 2.53, IntelliJ 2026.1, VS Code, Postman.
- **Machine notes:** Java 23 is still installed, but PATH and JAVA_HOME (user + system) point to 17. IntelliJ uses **Bundled Maven** (the wrapper/3.10 gave an "Unable to create injector" error). The project SDK is set to 17.
- **Project:** repo root `C:\projects\ledgerpay`, backend at `backend/`, package `com.ledgerpay`, main class `BackendApplication` (Initializr has no Name field now).
- **DB:** database `ledgerpay` (utf8mb4), app user `ledgerpay_app@localhost` (least privilege). Secrets live in `backend/.env` (gitignored), read via `spring.config.import=optional:file:.env[.properties]`. `.env.example` is committed.
- **Config:** `ddl-auto=update` (dev), `open-in-view=false`, actuator exposes `health,info`, `show-details=always` (change to admin-only in Phase 3).
- **Verified:** `/actuator/health` → 200, db UP (public by default). `/actuator/info` → 401 without auth, 200 with Basic Auth (generated password).
- **Pending decisions:** Node 20 vs 24 (plan says 20, which reached EOL in April 2026; decide in Phase 13). Flyway is optional and not in the plan (the user may choose it later).
- **Known warning:** a CVE in transitive `android-json`, which is test scope only. Recheck in Phase 12/17.
- **Next:** first commit `phase-0: project setup` + push to GitHub `ledgerpay`, then Phase 1 (ER diagram + API list in `docs/`).

---

## 11. Learning Mode (always follow)

> These rules apply in every session, on top of Section 0. If they conflict, Learning Mode wins.

1. **I want to LEARN while building.** Teach every new concept from the basics before we use it
   (Java, Spring Boot, JPA, Security, JWT, JDBC, multithreading, React, TypeScript, Docker,
   Jenkins, AWS, testing, etc.).
2. **For each new concept, teach in this order:**
   a) **What it is:** simple meaning in 2–3 lines + a real-life example
   b) **Why we need it** in LedgerPay
   c) **A tiny standalone example** (5–15 lines) I can run to understand it
   d) **Then apply it** to LedgerPay
3. **I type the code myself.** Give code in small chunks (one file or one method at a time) and
   explain the important lines. **Do NOT create or edit files unless I say "write it for me".**
4. **After each step:** tell me exactly how to run or test it and what output to expect. Then **WAIT**
   for me to say "done" or paste an error. If I paste an error, explain why it happened in
   simple words, then how to fix it.
5. **After each concept:** ask me 2–3 short check questions. Wait for my answers and correct me
   kindly if I'm wrong.
6. **Before a big topic:** ask me what I already know about it (1 question) so you don't
   over-explain or skip basics.
7. **Keep `docs/LEARNING_NOTES.md`.** After each concept, add short revision notes:
   concept, simple meaning, key code snippet, common mistakes, 1–2 interview questions.
8. **At the end of each phase:** recap what I learned, give 3–5 interview questions with short
   answers, remind me to git commit, and update the Progress Tracker.
9. **Use simple English, one step at a time.** Never move to the next step or phase until I say so.
10. **Optional / advanced topics:** tell me when something is optional or advanced, and let me choose
    whether to learn it now or later.
