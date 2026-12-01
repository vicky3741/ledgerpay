package com.ledgerpay.controller;

import com.ledgerpay.dto.AuthResponse;
import com.ledgerpay.dto.LoginRequest;
import com.ledgerpay.dto.RefreshRequest;
import com.ledgerpay.dto.RegisterRequest;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.security.AuthUser;
import com.ledgerpay.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Register, login, refresh, logout")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Create an account (CUSTOMER or MERCHANT)")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)                  // 201 = something new was created
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @Operation(summary = "Log in: get an access token (15 min) + refresh token (7 days)")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {     // 200 OK
        return authService.login(request);
    }

    @Operation(summary = "Get a new access token using the refresh token")
    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @Operation(summary = "Log out: revoke the refresh token (needs a Bearer token)")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)               // 204 = done, nothing to send back
    public void logout(@Valid @RequestBody RefreshRequest request,
                       @AuthenticationPrincipal AuthUser authUser) {
        authService.logout(request, authUser.id());
    }
}