package com.ledgerpay.dto;

import com.ledgerpay.entity.Refund;
import com.ledgerpay.entity.RefundStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundResponse(
        Long id,
        Long paymentId,
        BigDecimal amount,           // the customer got this
        BigDecimal feeReturned,      // LedgerPay paid this part, the merchant paid the rest
        String reason,
        RefundStatus status,
        String reference,
        Instant createdAt
) {
    public static RefundResponse from(Refund r) {
        return new RefundResponse(r.getId(), r.getPayment().getId(), r.getAmount(), r.getFeeReturned(),
                r.getReason(), r.getStatus(), r.getTransaction().getReference(), r.getCreatedAt());
    }
}