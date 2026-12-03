package com.ledgerpay.entity;

// The platform's own accounts: each exists exactly once
public enum SystemAccount {
    BANK_CLEARING,     // top-ups come from here (goes negative = money that entered from "the bank")
    PLATFORM_FEES,     // our 2% fee on payments (Phase 6)
    PAYOUT_CLEARING    // money paid out to merchants (Phase 10)
}