package com.ledgerpay.service;

import com.ledgerpay.dto.AuthResponse;
import com.ledgerpay.dto.LoginRequest;
import com.ledgerpay.dto.RefreshRequest;
import com.ledgerpay.dto.RegisterRequest;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.entity.Role;
import com.ledgerpay.entity.User;
import com.ledgerpay.entity.UserStatus;
import com.ledgerpay.exception.AccountFrozenException;
import com.ledgerpay.exception.DuplicateRequestException;
import com.ledgerpay.exception.InvalidCredentialsException;
import com.ledgerpay.repository.UserRepository;
import com.ledgerpay.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String UPI_SUFFIX = "@ledgerpay";
    private static final String BAD_LOGIN = "Email or password is wrong";   // same text for both cases

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AccountService accountService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, RefreshTokenService refreshTokenService,
                       AccountService accountService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.accountService = accountService;
    }

    @Transactional                                   // user + wallet: both saved, or neither
    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateRequestException("Email " + email + " is already registered");
        }

        String passwordHash = passwordEncoder.encode(request.password());   // BCrypt
        String upiId = generateUpiId(email);
        Role role = Role.valueOf(request.role());                           // "CUSTOMER" -> Role.CUSTOMER

        User user = new User(request.name().trim(), email, passwordHash, role, upiId);
        User saved = userRepository.save(user);
        accountService.createWallet(saved);                                 // every new user gets a wallet

        log.info("User registered: id={} role={} upiId={}", saved.getId(), saved.getRole(), saved.getUpiId());
        return UserResponse.from(saved);
    }

    @Transactional                                   // not readOnly: we save a refresh token
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.warn("Login failed: unknown email");
                    return new InvalidCredentialsException(BAD_LOGIN);
                });

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {   // BCrypt check
            log.warn("Login failed: wrong password for userId={}", user.getId());
            throw new InvalidCredentialsException(BAD_LOGIN);
        }

        if (user.getStatus() == UserStatus.FROZEN) {
            throw new AccountFrozenException("This account is frozen. Please contact support.");
        }

        String refreshToken = refreshTokenService.create(user);
        log.info("User logged in: id={} role={}", user.getId(), user.getRole());
        return buildAuthResponse(user, refreshToken);
    }

    // Old refresh token -> new access token + new refresh token
    public AuthResponse refresh(RefreshRequest request) {
        RefreshTokenService.Rotated rotated = refreshTokenService.rotate(request.refreshToken());
        return buildAuthResponse(rotated.user(), rotated.refreshToken());
    }

    public void logout(RefreshRequest request, Long userId) {
        refreshTokenService.revoke(request.refreshToken(), userId);
        log.info("User logged out: id={}", userId);
    }

    private AuthResponse buildAuthResponse(User user, String refreshToken) {
        return new AuthResponse(
                jwtService.generateAccessToken(user),
                refreshToken,
                "Bearer",
                jwtService.getAccessTokenSeconds(),
                UserResponse.from(user));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();             // "Vicky@X.com " -> "vicky@x.com"
    }

    // "vicky.abhang@gmail.com" -> "vickyabhang@ledgerpay"; if taken -> "vickyabhang1@ledgerpay", ...
    private String generateUpiId(String email) {
        String base = email.substring(0, email.indexOf('@')).replaceAll("[^a-z0-9]", "");
        if (base.isEmpty()) {
            base = "user";
        }
        String upiId = base + UPI_SUFFIX;
        int n = 1;
        while (userRepository.existsByUpiId(upiId)) {
            upiId = base + n + UPI_SUFFIX;
            n++;
        }
        return upiId;
    }
}