package com.ledgerpay.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RefundRequest(

        @NotNull @Positive
        @Digits(integer = 17, fraction = 2)
        BigDecimal amount,                           // full refund = the whole amount that is left

        @Size(max = 255)
        String reason                                // optional, e.g. "Wrong item"
) {}