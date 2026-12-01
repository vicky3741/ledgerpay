package com.ledgerpay.security;

import com.ledgerpay.entity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

// Not a @Component on purpose: SecurityConfig creates it, so it runs only inside Spring Security
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String AUTH_ERROR_ATTR = "ledgerpay.authError";   // why the token was rejected
    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);
    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER)) {
            filterChain.doFilter(request, response);     // no token: fine for public URLs, else 401 later
            return;
        }

        String token = header.substring(BEARER.length()).trim();
        try {
            Claims claims = jwtService.parse(token);     // checks signature + expiry
            AuthUser user = new AuthUser(
                    Long.valueOf(claims.getSubject()),
                    Role.valueOf(claims.get("role", String.class)));

            // "ROLE_CUSTOMER" = how Spring Security names roles
            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name()));
            var authentication = UsernamePasswordAuthenticationToken.authenticated(user, null, authorities);

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);   // = "this request is logged in as user X"

            MDC.put("userId", String.valueOf(user.id())); // every log line now shows who did it
        } catch (ExpiredJwtException e) {
            request.setAttribute(AUTH_ERROR_ATTR, "Access token has expired. Please refresh or log in again.");
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Rejected invalid JWT: {}", e.getClass().getSimpleName());   // never log the token
            request.setAttribute(AUTH_ERROR_ATTR, "Access token is invalid");
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("userId");
        }
    }
}