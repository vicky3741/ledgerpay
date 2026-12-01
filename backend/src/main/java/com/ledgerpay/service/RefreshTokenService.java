package com.ledgerpay.service;

import com.ledgerpay.entity.RefreshToken;
import com.ledgerpay.entity.User;
import com.ledgerpay.entity.UserStatus;
import com.ledgerpay.exception.AccountFrozenException;
import com.ledgerpay.exception.InvalidTokenException;
import com.ledgerpay.repository.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();       // crypto-strong random
    private static final String BAD_TOKEN = "Refresh token is invalid or expired";

    private final RefreshTokenRepository refreshTokenRepository;
    private final Duration ttl;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository,
                               @Value("${app.jwt.refresh-token-days}") long refreshTokenDays) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.ttl = Duration.ofDays(refreshTokenDays);
    }

    // Result of a refresh: the user + their NEW raw refresh token
    public record Rotated(User user, String refreshToken) {}

    // Login: make a new token. The client gets the RAW token once; the DB keeps only its hash.
    @Transactional
    public String create(User user) {
        return issue(user);
    }

    // Refresh: check the old token, revoke it, issue a new one (rotation)
    @Transactional(noRollbackFor = InvalidTokenException.class)   // keep "revoke all" even though we throw
    public Rotated rotate(String rawToken) {
        RefreshToken token = refreshTokenRepository.findByTokenHashWithUser(sha256(rawToken))
                .orElseThrow(() -> new InvalidTokenException(BAD_TOKEN));
        User user = token.getUser();

        if (token.isRevoked()) {
            // An already-used token came back -> maybe stolen. Log this user out everywhere.
            int count = refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
            log.warn("Refresh token reuse detected: userId={}, revoked {} tokens", user.getId(), count);
            throw new InvalidTokenException(BAD_TOKEN);
        }
        if (token.isExpired()) {
            throw new InvalidTokenException(BAD_TOKEN);
        }
        if (user.getStatus() == UserStatus.FROZEN) {
            throw new AccountFrozenException("This account is frozen. Please contact support.");
        }

        token.revoke();                         // dirty checking: saved automatically at commit
        String newToken = issue(user);
        log.info("Refresh token rotated: userId={}", user.getId());
        return new Rotated(user, newToken);
    }

    // Logout: revoke this token (only if it belongs to the logged-in user). Safe to call twice.
    @Transactional
    public void revoke(String rawToken, Long userId) {
        refreshTokenRepository.findByTokenHash(sha256(rawToken))
                .filter(t -> t.getUser().getId().equals(userId))
                .filter(t -> !t.isRevoked())
                .ifPresent(RefreshToken::revoke);
    }

    private String issue(User user) {
        byte[] bytes = new byte[32];                                          // 256 random bits
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokenRepository.save(new RefreshToken(user, sha256(raw), Instant.now().plus(ttl)));
        return raw;
    }

    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);                            // 64 hex characters
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);      // never happens on Java 17
        }
    }
}