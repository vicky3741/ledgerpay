package com.ledgerpay.exception;

import org.springframework.http.HttpStatus;

public class InvalidPinException extends ApiException {

    public InvalidPinException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "INVALID_PIN", message);        // 422
    }
}