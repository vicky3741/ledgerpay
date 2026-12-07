package com.ledgerpay.dto;

import com.ledgerpay.entity.Payment;
import com.ledgerpay.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

// What the shop sees: also the fee (customers don't see it)
public record MerchantPaymentResponse(
        Long id,
        Long orderId,
        String receipt,
        String customerUpiId,
        BigDecimal amount,
        BigDecimal fee,
        BigDecimal refundedAmount,
        PaymentStatus status,
        Instant createdAt
) {
    public static MerchantPaymentResponse from(Payment p) {
        return new MerchantPaymentResponse(p.getId(), p.getOrder().getId(), p.getOrder().getReceipt(),
                p.getCustomer().getUpiId(), p.getAmount(), p.getFee(), p.getRefundedAmount(),
                p.getStatus(), p.getCreatedAt());
    }
}
