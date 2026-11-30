package com.ledgerpay.exception;

import org.springframework.http.HttpStatus;

public class FraudBlockedException extends ApiException {

    public FraudBlockedException(String message) {
        super(HttpStatus.FORBIDDEN, "FRAUD_BLOCKED", message);                  // 403
    }
}