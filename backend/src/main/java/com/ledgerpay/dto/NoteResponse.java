package com.ledgerpay.dto;

import java.time.Instant;

public record NoteResponse(Long id, String content, Instant createdAt, Instant updatedAt) {
}