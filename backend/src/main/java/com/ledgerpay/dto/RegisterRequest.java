package com.ledgerpay.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank @Size(max = 100)
        String name,

        @NotBlank @Email @Size(max = 150)
        String email,

        @NotBlank @Size(min = 8, max = 72)              // BCrypt uses only the first 72 bytes
        String password,

        @NotBlank
        @Pattern(regexp = "CUSTOMER|MERCHANT",         // ADMIN can never self-register
                message = "must be CUSTOMER or MERCHANT")
        String role
) {}