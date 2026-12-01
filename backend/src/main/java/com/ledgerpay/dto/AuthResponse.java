package com.ledgerpay.dto;

// Sent back after login and refresh
public record AuthResponse(
        String accessToken,      // JWT, 15 min
        String refreshToken,     // random string, 7 days, use it at /auth/refresh
        String tokenType,        // always "Bearer"
        long expiresIn,          // seconds until the access token expires
        UserResponse user
) {}