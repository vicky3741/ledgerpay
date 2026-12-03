package com.ledgerpay.dto;

import com.ledgerpay.entity.EntryDirection;
import com.ledgerpay.entity.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

// One line of MY history
public record WalletTransactionResponse(
        Long transactionId,
        String reference,
        TransactionType type,         // TOPUP, TRANSFER...
        EntryDirection direction,     // CREDIT = money in, DEBIT = money out
        BigDecimal amount,
        String counterparty,          // other side: a UPI ID, or a system account like BANK_CLEARING
        Instant createdAt
) {}