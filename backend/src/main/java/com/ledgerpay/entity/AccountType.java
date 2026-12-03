package com.ledgerpay.entity;

public enum AccountType {
    WALLET,            // a customer's or merchant's money
    MERCHANT_PENDING,  // merchant money waiting for settlement (Phase 6)
    SYSTEM             // platform accounts (BANK_CLEARING, PLATFORM_FEES, PAYOUT_CLEARING)
}