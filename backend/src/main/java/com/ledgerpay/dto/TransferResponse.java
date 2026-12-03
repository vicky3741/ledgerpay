package com.ledgerpay.dto;

import com.ledgerpay.entity.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferResponse(
        Long transactionId,
        String reference,
        TransactionStatus status,
        String fromUpiId,
        String toUpiId,
        BigDecimal amount,
        Instant createdAt
) {}