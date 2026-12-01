package com.ledgerpay.controller;

import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.security.AuthUser;
import com.ledgerpay.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Users", description = "The logged-in user's profile")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "My profile (needs a Bearer token)")
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthUser authUser) {   // who is logged in (from JWT)
        return userService.getById(authUser.id());
    }
}