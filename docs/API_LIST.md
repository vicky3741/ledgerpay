# LedgerPay API List

All endpoints are under **`/api/v1`**. Requests and responses use **JSON**.
Logged-in calls send `Authorization: Bearer <access_token>` (JWT).

**Legend:** 🔑 = needs an `Idempotency-Key` header (makes a POST safe to retry) · *(own)* = only your own data

## Endpoints (33)

| # | Group | Method | Path | Who | What it does |
|---|---|---|---|---|---|
| 1 | Auth | POST | `/auth/register` | Public | Create an account (+ wallet + UPI ID) |
| 2 | Auth | POST | `/auth/login` | Public | Get an access token (15 min) + refresh token (7 days) |
| 3 | Auth | POST | `/auth/refresh` | Public | Get a new access token using the refresh token |
| 4 | Auth | POST | `/auth/logout` | Logged in | Revoke the refresh token |
| 5 | Wallet | GET | `/me` | Logged in | My profile |
| 6 | Wallet | GET | `/wallet/balance` | Customer | My balance |
| 7 | Wallet | POST | `/wallet/topup` | Customer | Add simulated money (BANK_CLEARING → wallet) |
| 8 | Wallet | POST | `/wallet/pin` | Customer | Set or change the UPI PIN |
| 9 | Wallet | GET | `/wallet/transactions?page=&size=` | Customer | My transaction history (paginated) |
| 10 | Transfer | POST | `/transfers` 🔑 | Customer | Send money by UPI ID (needs PIN) |
| 11 | Transfer | GET | `/transfers/{id}` | Customer *(own)* | One transfer's details |
| 12 | Merchant | POST | `/merchants/onboard` | Merchant | Create a business profile + pending account |
| 13 | Merchant | POST | `/orders` | Merchant | Create a payment order (expires in 15 min) |
| 14 | Merchant | GET | `/orders/{id}` | Customer / Merchant | Order details (used by the checkout page) |
| 15 | Merchant | GET | `/merchants/payments` | Merchant | Payments I received |
| 16 | Merchant | GET | `/merchants/analytics` | Merchant | Daily volume, success rate, refund rate, top customers |
| 17 | Payment | POST | `/orders/{id}/pay` 🔑 | Customer | Pay an order with the UPI PIN |
| 18 | Payment | GET | `/payments/{id}` | Customer / Merchant *(own)* | Payment status |
| 19 | Refund | POST | `/payments/{id}/refunds` 🔑 | Merchant *(own)* | Full or partial refund |
| 20 | Refund | GET | `/merchants/refunds` | Merchant | My refunds |
| 21 | Webhook | PUT | `/merchants/webhook` | Merchant | Set the webhook URL |
| 22 | Webhook | GET | `/merchants/webhook/deliveries` | Merchant | Delivery log (attempts, status codes) |
| 23 | Webhook | POST | `/merchants/webhook/deliveries/{id}/retry` | Merchant *(own)* | Retry a failed delivery now |
| 24 | Settlement | POST | `/admin/settlements/run` | Admin | Run settlement now (normally a daily job) |
| 25 | Settlement | GET | `/merchants/settlements` | Merchant | My payouts |
| 26 | Settlement | GET | `/admin/reconciliation` | Admin | Ledger vs balances vs bank-statement mismatch report |
| 27 | Admin | GET | `/admin/users` | Admin | List and search users |
| 28 | Admin | PATCH | `/admin/users/{id}/status` | Admin | Freeze or unfreeze a user |
| 29 | Admin | GET | `/admin/fraud-events` | Admin | Fraud alerts |
| 30 | Admin | GET | `/admin/ledger/health` | Admin | Find unbalanced transactions (debits ≠ credits) |
| 31 | Admin | GET | `/admin/stats` | Admin | Platform totals and counts |
| 32 | Admin | GET | `/admin/audit-logs` | Admin | Who did what |
| 33 | Testing | POST | `/mock-merchant/webhook` | Public (test only) | Fake merchant server that verifies the HMAC signature |

## Error codes

Errors are returned as clean JSON by a global exception handler. The exact format is defined in Phase 2.

| Code | When |
|---|---|
| 400 Bad Request | Invalid input (missing field, bad email, amount ≤ 0), or a missing / badly formatted `Idempotency-Key` |
| 401 Unauthorized | Not logged in, or the token expired |
| 403 Forbidden | Wrong role, frozen user, or blocked by a fraud rule |
| 404 Not Found | The resource doesn't exist (or isn't yours) |
| 409 Conflict | Duplicate (email / UPI ID taken), the same `Idempotency-Key` with a different request, or `ACCOUNT_BUSY` (too many payments on one account at once; no money moved, safe to retry with the same key) |
| 422 Unprocessable Entity | Business rule broken: insufficient balance, wrong PIN, order expired, over-refund |

## Design rules
- URLs are **nouns**; the HTTP method is the action (`POST /orders`, not `/createOrder`).
- Child resources are **nested** under their parent (`/payments/{id}/refunds`).
- `POST` is **not idempotent**, so money-moving POSTs require an `Idempotency-Key`.
- See also: [ER diagram](er-diagram.png) · [Payment states](payment-states.md)
