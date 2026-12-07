package com.ledgerpay.controller;

import com.ledgerpay.dto.MerchantPaymentResponse;
import com.ledgerpay.dto.MerchantResponse;
import com.ledgerpay.dto.OnboardMerchantRequest;
import com.ledgerpay.dto.PageResponse;
import com.ledgerpay.security.AuthUser;
import com.ledgerpay.service.MerchantService;
import com.ledgerpay.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/merchants")
@PreAuthorize("hasRole('MERCHANT')")
@Tag(name = "Merchants", description = "Onboarding and received payments")
public class MerchantController {

    private final MerchantService merchantService;
    private final PaymentService paymentService;

    public MerchantController(MerchantService merchantService, PaymentService paymentService) {
        this.merchantService = merchantService;
        this.paymentService = paymentService;
    }

    @Operation(summary = "Create my business profile (once)")
    @PostMapping("/onboard")
    @ResponseStatus(HttpStatus.CREATED)
    public MerchantResponse onboard(@Valid @RequestBody OnboardMerchantRequest request,
                                    @AuthenticationPrincipal AuthUser me) {
        return merchantService.onboard(me.id(), request);
    }

    @Operation(summary = "Payments for my orders (newest first, paged)")
    @GetMapping("/payments")
    public PageResponse<MerchantPaymentResponse> payments(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @AuthenticationPrincipal AuthUser me) {
        return paymentService.listForMerchant(me.id(), page, size);
    }
}
