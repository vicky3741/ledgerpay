package com.ledgerpay.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// No amount here: the customer pays exactly what the order says
public record PayOrderRequest(
        @NotBlank
        @Pattern(regexp = "\\d{4}|\\d{6}", message = "must be 4 or 6 digits")
        String pin
) {}
