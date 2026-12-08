# Payment & Order States

## Payment states

```mermaid
stateDiagram-v2
    [*] --> CREATED : customer starts paying
    CREATED --> SUCCESS : PIN ok + money moved
    CREATED --> FAILED : wrong PIN / low balance / fraud block
    SUCCESS --> PARTIALLY_REFUNDED : partial refund
    SUCCESS --> REFUNDED : full refund
    PARTIALLY_REFUNDED --> PARTIALLY_REFUNDED : another partial refund
    PARTIALLY_REFUNDED --> REFUNDED : remaining amount refunded
    FAILED --> [*]
    REFUNDED --> [*]
```

| From | To | When | Rule |
|---|---|---|---|
| CREATED | SUCCESS | PIN correct, balance enough, fraud check passed | ledger: customer DEBIT, merchant pending + fee CREDIT |
| CREATED | FAILED | wrong PIN, low balance, or fraud BLOCK | no money moves, `transaction_id` stays NULL |
| SUCCESS | PARTIALLY_REFUNDED | refund < remaining amount | `refunded_amount + refund <= amount` |
| SUCCESS / PARTIALLY_REFUNDED | REFUNDED | refund = remaining amount | `refunded_amount == amount` |
| FAILED, REFUNDED | (none) | final states | any action → error |

## Order states

```mermaid
stateDiagram-v2
    [*] --> CREATED : merchant creates order
    CREATED --> PAID : payment SUCCESS
    CREATED --> EXPIRED : 15 minutes passed
    PAID --> [*]
    EXPIRED --> [*]
```

- An order can be paid **only** while it's `CREATED` and `now < expires_at`.
- A failed payment attempt leaves the order `CREATED`, so the customer can try again.
- `PAID` is set with one conditional update (`... WHERE status = 'CREATED' AND expires_at > now`), so two customers can never both pay the same order.
- There is no background job for expiry: an unpaid order counts as `EXPIRED` as soon as `expires_at` has passed, even if its row still says `CREATED`.
- The payment state `CREATED` is never stored: only the result (`SUCCESS` or `FAILED`) is saved.
- A refund is also one conditional update (`... WHERE refunded_amount + refund <= amount`), so parallel refunds can never give back more than was paid.
- LedgerPay returns its share of the fee. Refund ₹200 of ₹500 (fee ₹10): the merchant pays ₹196, LedgerPay ₹4.
