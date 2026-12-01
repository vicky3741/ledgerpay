package com.ledgerpay.security;

import com.ledgerpay.entity.Role;

// "Who is logged in" for the current request (built from the JWT, no DB call)
public record AuthUser(Long id, Role role) {}