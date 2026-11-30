package com.ledgerpay.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)   // hide fields that are null (e.g. fieldErrors on a 404)
public record ApiError(
        Instant timestamp,                   // when it happened
        int status,                          // 400, 404, 409, 422...
        String error,                        // short code, e.g. VALIDATION_FAILED
        String message,                      // a sentence a human can read
        String path,                         // which URL failed
        String correlationId,                // tracking number → find this request in the logs
        Map<String, String> fieldErrors      // field → problem (only for validation errors)
) {
}