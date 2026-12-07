package com.ledgerpay.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateOrderRequest(

        @NotNull
        @DecimalMin("1.00")                          // below 1 rupee, the 2% fee could round to 0.00
        @DecimalMax("100000.00")
        @Digits(integer = 17, fraction = 2)
        BigDecimal amount,

        @Size(max = 100)
        String receipt                               // optional, e.g. "BILL-1001"
) {}
