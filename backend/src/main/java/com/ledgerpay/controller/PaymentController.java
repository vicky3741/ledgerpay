package com.ledgerpay.controller;

import com.ledgerpay.dto.PayOrderRequest;
import com.ledgerpay.dto.PaymentResponse;
import com.ledgerpay.security.AuthUser;
import com.ledgerpay.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Payments", description = "Pay an order")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Operation(summary = "Pay an order (needs your UPI PIN and an Idempotency-Key)")
    @PostMapping("/orders/{id}/pay")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public PaymentResponse pay(@PathVariable("id") Long orderId,
                               @RequestHeader("Idempotency-Key") String idempotencyKey,
                               @Valid @RequestBody PayOrderRequest request,
                               @AuthenticationPrincipal AuthUser me) {
        return paymentService.pay(me.id(), orderId, idempotencyKey, request);
    }

    @Operation(summary = "Payment status (only if you paid it or received it)")
    @GetMapping("/payments/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'MERCHANT')")
    public PaymentResponse get(@PathVariable("id") Long id, @AuthenticationPrincipal AuthUser me) {
        return paymentService.get(me.id(), id);
    }
}
