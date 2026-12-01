package com.ledgerpay.dto;

import com.ledgerpay.entity.Role;
import com.ledgerpay.entity.User;
import com.ledgerpay.entity.UserStatus;

import java.time.Instant;

// What the client sees about a user. NO passwordHash, NO pinHash.
public record UserResponse(
        Long id,
        String name,
        String email,
        Role role,
        String upiId,
        UserStatus status,
        Instant createdAt
) {
    public static UserResponse from(User user) {        // entity -> safe DTO
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getUpiId(),
                user.getStatus(),
                user.getCreatedAt()
        );
    }
}