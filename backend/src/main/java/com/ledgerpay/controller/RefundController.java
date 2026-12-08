package com.ledgerpay.controller;

import com.ledgerpay.dto.PageResponse;
import com.ledgerpay.dto.RefundRequest;
import com.ledgerpay.dto.RefundResponse;
import com.ledgerpay.security.AuthUser;
import com.ledgerpay.service.RefundService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('MERCHANT')")
@Tag(name = "Refunds", description = "Give money back to a customer")
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    @Operation(summary = "Refund all or part of a payment (needs an Idempotency-Key)")
    @PostMapping("/payments/{id}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundResponse refund(@PathVariable("id") Long paymentId,
                                 @RequestHeader("Idempotency-Key") String idempotencyKey,
                                 @Valid @RequestBody RefundRequest request,
                                 @AuthenticationPrincipal AuthUser me) {
        return refundService.refund(me.id(), paymentId, idempotencyKey, request);
    }

    @Operation(summary = "My refunds (newest first, paged)")
    @GetMapping("/merchants/refunds")
    public PageResponse<RefundResponse> list(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @AuthenticationPrincipal AuthUser me) {
        return refundService.listForMerchant(me.id(), page, size);
    }
}