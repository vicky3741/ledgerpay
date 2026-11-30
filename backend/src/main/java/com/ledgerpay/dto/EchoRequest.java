package com.ledgerpay.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record EchoRequest(

        @NotBlank @Size(max = 50)
        String name,

        @NotBlank @Email
        String email,

        @NotNull @Positive @Digits(integer = 17, fraction = 2)
        BigDecimal amount
) {
}