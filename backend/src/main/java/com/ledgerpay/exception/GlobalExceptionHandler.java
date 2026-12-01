package com.ledgerpay.exception;

import com.ledgerpay.config.CorrelationIdFilter;
import com.ledgerpay.dto.ApiError;
import com.ledgerpay.security.JwtAuthFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice                                    // watches ALL controllers
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 404 / 409 / 422 / 403 / 401: ALL our own LedgerPay exceptions (children of ApiException)
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(ApiException ex, HttpServletRequest request) {
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), request, null);
    }

    // 400: @Valid failed (empty name, bad email, negative amount...)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex,
                                                     HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(fe.getField(), fe.getDefaultMessage());   // field → message
        }
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields are invalid", request, fieldErrors);
    }

    // 400: the body is not valid JSON (missing comma, "amount": "abc", empty body)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleBadJson(HttpMessageNotReadableException ex,
                                                  HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "MALFORMED_JSON",
                "Request body is missing or is not valid JSON", request, null);
    }

    // 400: a URL value has the wrong type (e.g. /transfers/abc when a number id is expected)
    @ExceptionHandler(TypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(TypeMismatchException ex,
                                                       HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER",
                "A parameter has the wrong type", request, null);
    }

    // 401: no token, bad token, or expired token
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleUnauthenticated(AuthenticationException ex,
                                                          HttpServletRequest request) {
        Object reason = request.getAttribute(JwtAuthFilter.AUTH_ERROR_ATTR);    // set by JwtAuthFilter
        String message = (reason != null) ? reason.toString() : "Please log in first (send a Bearer token)";
        return build(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message, request, null);
    }

    // 403: logged in, but this role is not allowed (also catches @PreAuthorize in Step 6)
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex,
                                                       HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "You don't have permission to do this", request, null);
    }

    // 409: the DB's UNIQUE rule blocked a duplicate (e.g. two sign-ups with the same email at once)
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex,
                                                        HttpServletRequest request) {
        log.warn("DB constraint violated on {} {}", request.getMethod(), request.getRequestURI());
        return build(HttpStatus.CONFLICT, "DUPLICATE_REQUEST",
                "This record already exists", request, null);
    }

    // SAFETY NET: anything not handled above
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {

        // Spring's own web errors (unknown URL 404, wrong method 405...) already know their status
        if (ex instanceof ErrorResponse springError) {
            HttpStatusCode status = springError.getStatusCode();
            HttpStatus named = HttpStatus.resolve(status.value());
            String code = (named != null) ? named.name() : "REQUEST_ERROR";      // e.g. "NOT_FOUND"
            return build(status, code, springError.getBody().getDetail(), request, null);
        }

        // A real bug: full details go to the LOG only, never to the client
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Something went wrong. Please try again later.", request, null);
    }

    // Helper: builds the same ApiError shape for every handler
    private ResponseEntity<ApiError> build(HttpStatusCode status, String code, String message,
                                           HttpServletRequest request, Map<String, String> fieldErrors) {
        ApiError body = new ApiError(
                Instant.now(),
                status.value(),
                code,
                message,
                request.getRequestURI(),
                MDC.get(CorrelationIdFilter.MDC_KEY),    // the request's tracking number
                fieldErrors
        );
        return ResponseEntity.status(status).body(body);
    }
}