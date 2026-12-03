package com.ledgerpay.dto;

import java.math.BigDecimal;

public record BalanceResponse(
        Long accountId,
        String upiId,
        BigDecimal balance,      // e.g. 0.00
        String currency          // "INR"
) {}