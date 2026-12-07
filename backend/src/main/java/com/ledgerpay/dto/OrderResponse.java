package com.ledgerpay.dto;

import com.ledgerpay.entity.OrderStatus;
import com.ledgerpay.entity.PaymentOrder;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderResponse(
        Long id,
        String businessName,
        BigDecimal amount,
        String receipt,
        OrderStatus status,
        Instant expiresAt,
        Instant createdAt
) {
    public static OrderResponse from(PaymentOrder o) {
        return new OrderResponse(o.getId(), o.getMerchant().getBusinessName(), o.getAmount(), o.getReceipt(),
                o.getStatus(), o.getExpiresAt(), o.getCreatedAt());
    }
}
