package com.ledgerpay.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SetPinRequest(

        @NotBlank
        @Pattern(regexp = "\\d{4}|\\d{6}", message = "must be 4 or 6 digits")
        String pin,

        @Pattern(regexp = "\\d{4}|\\d{6}", message = "must be 4 or 6 digits")
        String currentPin            // only needed when CHANGING an existing PIN
) {}