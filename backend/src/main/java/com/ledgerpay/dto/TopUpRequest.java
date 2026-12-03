package com.ledgerpay.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record TopUpRequest(
        @NotNull
        @Positive                                   // > 0
        @Digits(integer = 17, fraction = 2)         // max 2 decimals (paise)
        @DecimalMax("100000.00")                    // sanity cap per top-up (simulated money)
        BigDecimal amount
) {}