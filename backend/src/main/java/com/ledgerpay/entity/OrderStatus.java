package com.ledgerpay.entity;

public enum OrderStatus {
    CREATED,   // waiting for payment
    PAID,      // paid (final)
    EXPIRED    // 15 minutes passed without a payment (final)
}
