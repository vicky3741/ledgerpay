package com.ledgerpay.exception;

import org.springframework.http.HttpStatus;

// 422: the request is valid, but a business rule says no (e.g. "can't send money to yourself")
public class BusinessRuleException extends ApiException {
    public BusinessRuleException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "BUSINESS_RULE_VIOLATION", message);
    }
}