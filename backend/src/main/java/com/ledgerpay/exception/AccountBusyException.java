package com.ledgerpay.exception;

import org.springframework.http.HttpStatus;

// 409: too many payments hit the same account at once, even after retries. No money moved.
public class AccountBusyException extends ApiException {

    public AccountBusyException() {
        super(HttpStatus.CONFLICT, "ACCOUNT_BUSY",
                "This account is busy right now. No money was moved. Please try again.");
    }
}
