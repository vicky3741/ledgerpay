package com.ledgerpay.dto;

import com.ledgerpay.entity.Payment;
import com.ledgerpay.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        Long orderId,
        String businessName,
        BigDecimal amount,
        BigDecimal refundedAmount,
        PaymentStatus status,
        String reference,            // TXN-..., null if the payment failed
        Instant createdAt
) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getOrder().getId(), p.getOrder().getMerchant().getBusinessName(),
                p.getAmount(), p.getRefundedAmount(), p.getStatus(),
                p.getTransaction() == null ? null : p.getTransaction().getReference(), p.getCreatedAt());
    }
}
