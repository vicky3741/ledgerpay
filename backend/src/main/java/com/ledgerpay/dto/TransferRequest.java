package com.ledgerpay.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TransferRequest(

        @NotBlank @Size(max = 100)
        String toUpiId,                              // e.g. "ravi@ledgerpay"

        @NotNull @Positive
        @Digits(integer = 17, fraction = 2)
        @DecimalMax("100000.00")
        BigDecimal amount,

        @NotBlank
        @Pattern(regexp = "\\d{4}|\\d{6}", message = "must be 4 or 6 digits")
        String pin
) {}