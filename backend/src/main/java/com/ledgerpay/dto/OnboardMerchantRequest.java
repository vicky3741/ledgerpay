package com.ledgerpay.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// No feePercent here: a merchant must not be able to choose their own fee
public record OnboardMerchantRequest(
        @NotBlank @Size(max = 150)
        String businessName
) {}
