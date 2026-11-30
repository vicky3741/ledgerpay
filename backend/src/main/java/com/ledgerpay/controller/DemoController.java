package com.ledgerpay.controller;

import com.ledgerpay.dto.EchoRequest;
import com.ledgerpay.exception.DuplicateRequestException;
import com.ledgerpay.exception.FraudBlockedException;
import com.ledgerpay.exception.InsufficientBalanceException;
import com.ledgerpay.exception.InvalidPinException;
import com.ledgerpay.exception.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/demo")
@Tag(name = "Demo", description = "Test endpoints for learning (will be removed)")
public class DemoController {

    @Operation(summary = "Send JSON, get the same JSON back")
    @PostMapping("/echo")
    public EchoRequest echo(@Valid @RequestBody EchoRequest request) {   // @Valid = check the rules first
        return request;
    }

    @Operation(summary = "Throw a sample error: not-found, duplicate, balance, pin, fraud, crash")
    @GetMapping("/errors/{type}")
    public String throwError(@PathVariable("type") String type) {        // {type} from the URL
        if (type.equals("not-found")) {
            throw new ResourceNotFoundException("Order 42 not found");
        }
        if (type.equals("duplicate")) {
            throw new DuplicateRequestException("Email vicky@test.com is already registered");
        }
        if (type.equals("balance")) {
            throw new InsufficientBalanceException("Balance 70.00 is less than 500.00");
        }
        if (type.equals("pin")) {
            throw new InvalidPinException("Wrong UPI PIN");
        }
        if (type.equals("fraud")) {
            throw new FraudBlockedException("Too many payments in 1 minute");
        }
        if (type.equals("crash")) {
            // simulates a real bug; this secret text must NOT reach the client
            throw new IllegalStateException("SECRET internal detail: DB host 10.0.0.5 is down");
        }
        return "No error for type: " + type;
    }
}