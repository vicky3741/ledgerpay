package com.ledgerpay.controller;

import com.ledgerpay.dto.TransferRequest;
import com.ledgerpay.dto.TransferResponse;
import com.ledgerpay.security.AuthUser;
import com.ledgerpay.service.TransferService;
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
@RequestMapping("/api/v1/transfers")
@PreAuthorize("hasAnyRole('CUSTOMER', 'MERCHANT')")
@Tag(name = "Transfers", description = "Send money by UPI ID")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    // The app makes a new key (UUID) for each NEW payment, and sends the SAME key when it retries
    @Operation(summary = "Send money to a UPI ID (needs your UPI PIN and an Idempotency-Key)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse transfer(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                     @Valid @RequestBody TransferRequest request,
                                     @AuthenticationPrincipal AuthUser me) {
        return transferService.transfer(me.id(), idempotencyKey, request);
    }

    @Operation(summary = "One transfer (only if you sent or received it)")
    @GetMapping("/{id}")
    public TransferResponse get(@PathVariable("id") Long id, @AuthenticationPrincipal AuthUser me) {
        return transferService.getTransfer(me.id(), id);
    }
}
