package com.ledgerpay.entity;

public enum RefundStatus {
    SUCCESS,   // money is back with the customer
    FAILED     // not used for now: a rejected refund is only an error, no row is saved
}