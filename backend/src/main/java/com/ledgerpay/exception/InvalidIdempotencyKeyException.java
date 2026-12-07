package com.ledgerpay.exception;

import org.springframework.http.HttpStatus;

// 400: the Idempotency-Key header has a bad format
public class InvalidIdempotencyKeyException extends ApiException {

    public InvalidIdempotencyKeyException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY",
                "Idempotency-Key must be 8 to 100 letters, digits, '-' or '_' (a UUID is best)");
    }
}
