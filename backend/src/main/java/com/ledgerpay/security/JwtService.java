package com.ledgerpay.security;

import com.ledgerpay.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey key;
    private final Duration accessTokenTtl;          // TTL = "time to live"

    // @Value reads values from application.properties
    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-token-minutes}") long accessTokenMinutes) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));   // text -> secret key
        this.accessTokenTtl = Duration.ofMinutes(accessTokenMinutes);
    }

    // Login -> create a signed token: "who" (sub) + "what role" + "valid until"
    public String generateAccessToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))        // sub = user id
                .claim("role", user.getRole().name())         // custom claim
                .issuedAt(Date.from(now))                     // iat
                .expiration(Date.from(now.plus(accessTokenTtl)))   // exp
                .signWith(key)                                // signature (HMAC-SHA)
                .compact();                                   // -> "xxx.yyy.zzz"
    }

    // Used in Step 4: checks the signature + expiry, returns the payload.
    // Throws JwtException if the token is fake, changed, or expired.
    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getAccessTokenSeconds() {
        return accessTokenTtl.toSeconds();              // 15 min -> 900
    }
}