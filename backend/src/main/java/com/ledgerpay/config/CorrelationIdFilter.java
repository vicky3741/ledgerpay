package com.ledgerpay.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

@Component                                   // Spring creates it and adds it to every request
@Order(Ordered.HIGHEST_PRECEDENCE)           // run FIRST, even before Spring Security
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    // accept the client's ID only if it's short and safe (letters, digits, dashes)
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // 1) reuse the client's ID, or create a new one
        String correlationId = request.getHeader(HEADER);
        if (correlationId == null || !SAFE_ID.matcher(correlationId).matches()) {
            correlationId = UUID.randomUUID().toString();
        }

        long start = System.currentTimeMillis();
        MDC.put(MDC_KEY, correlationId);             // 2) write it in the request's "notebook"
        response.setHeader(HEADER, correlationId);   // 3) send it back to the client

        try {
            filterChain.doFilter(request, response); // 4) let the request continue (security, controller...)
        } finally {
            long tookMs = System.currentTimeMillis() - start;
            log.info("{} {} -> {} in {} ms",          // 5) one summary line per request
                    request.getMethod(), request.getRequestURI(), response.getStatus(), tookMs);
            MDC.remove(MDC_KEY);                     // 6) ALWAYS clean up (threads are reused!)
        }
    }
}