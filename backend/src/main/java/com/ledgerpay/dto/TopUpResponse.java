package com.ledgerpay.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record TopUpResponse(
        Long transactionId,
        String reference,        // e.g. TXN-3F9A...
        BigDecimal amount,
        BigDecimal balance,      // new wallet balance
        Instant createdAt
) {}