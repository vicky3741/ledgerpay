package com.ledgerpay.exception;

import org.springframework.http.HttpStatus;

// Parent of all LedgerPay errors. abstract = never thrown directly, only its children.
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;   // e.g. 404
    private final String code;         // e.g. "NOT_FOUND"

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);                // message → getMessage()
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}