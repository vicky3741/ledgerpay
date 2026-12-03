package com.ledgerpay.ledger;

import com.ledgerpay.entity.Account;
import com.ledgerpay.entity.EntryDirection;

import java.math.BigDecimal;

// "Move this amount out of / into this account": one future ledger entry
public record Posting(Account account, EntryDirection direction, BigDecimal amount) {

    public static Posting debit(Account account, BigDecimal amount) {
        return new Posting(account, EntryDirection.DEBIT, amount);
    }

    public static Posting credit(Account account, BigDecimal amount) {
        return new Posting(account, EntryDirection.CREDIT, amount);
    }
}