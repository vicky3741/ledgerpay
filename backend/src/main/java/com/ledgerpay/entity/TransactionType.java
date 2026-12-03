package com.ledgerpay.entity;

public enum TransactionType {
    TOPUP,       // bank -> wallet
    TRANSFER,    // wallet -> wallet (UPI ID)
    PAYMENT,     // customer -> merchant (Phase 6)
    REFUND,      // merchant -> customer (Phase 7)
    SETTLEMENT   // merchant pending -> payout (Phase 10)
}