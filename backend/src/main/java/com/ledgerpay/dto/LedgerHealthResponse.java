package com.ledgerpay.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record LedgerHealthResponse(
        boolean healthy,                       // true only if ALL checks pass
        BigDecimal totalDebits,
        BigDecimal totalCredits,               // must equal totalDebits
        BigDecimal sumOfAllBalances,           // must be 0.00
        List<Long> unbalancedTransactionIds,   // must be empty
        List<Long> mismatchedAccountIds,       // must be empty
        Instant checkedAt
) {}