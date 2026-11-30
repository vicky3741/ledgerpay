package com.ledgerpay.exception;

import org.springframework.http.HttpStatus;

public class DuplicateRequestException extends ApiException {

    public DuplicateRequestException(String message) {
        super(HttpStatus.CONFLICT, "DUPLICATE_REQUEST", message);               // 409
    }
}