package com.ledgerpay.dto;

import com.ledgerpay.entity.Merchant;

import java.math.BigDecimal;
import java.time.Instant;

public record MerchantResponse(
        Long id,
        String businessName,
        BigDecimal feePercent,
        Instant createdAt
) {
    public static MerchantResponse from(Merchant m) {
        return new MerchantResponse(m.getId(), m.getBusinessName(), m.getFeePercent(), m.getCreatedAt());
    }
}
