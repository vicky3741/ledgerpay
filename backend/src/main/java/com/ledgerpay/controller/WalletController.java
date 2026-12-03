package com.ledgerpay.controller;

import com.ledgerpay.dto.BalanceResponse;
import com.ledgerpay.dto.PageResponse;
import com.ledgerpay.dto.SetPinRequest;
import com.ledgerpay.dto.TopUpRequest;
import com.ledgerpay.dto.TopUpResponse;
import com.ledgerpay.dto.WalletTransactionResponse;
import com.ledgerpay.security.AuthUser;
import com.ledgerpay.service.AccountService;
import com.ledgerpay.service.PinService;
import com.ledgerpay.service.WalletService;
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
@RequestMapping("/api/v1/wallet")
@PreAuthorize("hasAnyRole('CUSTOMER', 'MERCHANT')")     // admins have no wallet
@Tag(name = "Wallet", description = "Balance, top-up, PIN, history")
public class WalletController {

    private final AccountService accountService;
    private final WalletService walletService;
    private final PinService pinService;

    public WalletController(AccountService accountService, WalletService walletService, PinService pinService) {
        this.accountService = accountService;
        this.walletService = walletService;
        this.pinService = pinService;
    }

    @Operation(summary = "My wallet balance")
    @GetMapping("/balance")
    public BalanceResponse balance(@AuthenticationPrincipal AuthUser me) {
        return accountService.getBalance(me.id());
    }

    @Operation(summary = "Add money to my wallet (simulated bank top-up)")
    @PostMapping("/topup")
    @ResponseStatus(HttpStatus.CREATED)                  // a new transaction was created
    public TopUpResponse topUp(@Valid @RequestBody TopUpRequest request,
                               @AuthenticationPrincipal AuthUser me) {
        return walletService.topUp(me.id(), request.amount());
    }

    @Operation(summary = "Set or change my UPI PIN (4 or 6 digits)")
    @PostMapping("/pin")
    @ResponseStatus(HttpStatus.NO_CONTENT)               // 204: done, nothing to return
    public void setPin(@Valid @RequestBody SetPinRequest request,
                       @AuthenticationPrincipal AuthUser me) {
        pinService.setPin(me.id(), request);
    }

    @Operation(summary = "My transaction history (newest first, paged)")
    @GetMapping("/transactions")
    public PageResponse<WalletTransactionResponse> history(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @AuthenticationPrincipal AuthUser me) {
        return walletService.history(me.id(), page, size);
    }
}