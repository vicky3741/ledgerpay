package com.ledgerpay.controller;

import com.ledgerpay.dto.LedgerHealthResponse;
import com.ledgerpay.dto.PageResponse;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.ledger.LedgerService;
import com.ledgerpay.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")                    // EVERY method here: ADMIN only (else 403)
@Tag(name = "Admin", description = "Admin-only APIs")
public class AdminController {

    private final UserService userService;
    private final LedgerService ledgerService;

    public AdminController(UserService userService, LedgerService ledgerService) {
        this.userService = userService;
        this.ledgerService = ledgerService;
    }

    @Operation(summary = "List all users (paged)")
    @GetMapping("/users")
    public PageResponse<UserResponse> listUsers(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return userService.listUsers(page, size);
    }

    @Operation(summary = "Ledger self-test: debits == credits, balances sum to 0, no mismatches")
    @GetMapping("/ledger/health")
    public LedgerHealthResponse ledgerHealth() {
        return ledgerService.checkHealth();
    }
}