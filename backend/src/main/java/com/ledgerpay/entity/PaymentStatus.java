package com.ledgerpay.entity;

public enum PaymentStatus {
    CREATED,              // started (never saved for now: we save only the result)
    SUCCESS,              // money moved
    FAILED,               // wrong PIN or low balance, no money moved
    PARTIALLY_REFUNDED,   // Phase 7
    REFUNDED              // Phase 7
}
