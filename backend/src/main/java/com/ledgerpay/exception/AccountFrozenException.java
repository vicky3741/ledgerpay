package com.ledgerpay.exception;

import org.springframework.http.HttpStatus;

public class AccountFrozenException extends ApiException {
    public AccountFrozenException(String message) {
        super(HttpStatus.FORBIDDEN, "ACCOUNT_FROZEN", message);            // 403
    }
}