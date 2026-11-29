package com.g1.apigateway.web;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

/**
 * The platform's single error format, identical to the one returned by ms-identite-ins, used for
 * every error the gateway produces itself (missing/invalid token, rate limit, unknown route,
 * unavailable or timed-out service, circuit-breaker fallback). Errors returned by a downstream
 * service are passed through unchanged (they already use this format).
 * <pre>
 * {"status": 429, "error": "Too Many Requests", "code": "TOO_MANY_REQUESTS", "message": "…",
 *  "path": "/oauth2/token", "timestamp": "…", "correlation_id": "…", "details": []}
 * </pre>
 */
public record ErrorResponse(
        int status,
        String error,
        String code,
        String message,
        String path,
        Instant timestamp,
        @JsonProperty("correlation_id") String correlationId,
        List<FieldErrorDetail> details) {

    /** One invalid field (JSON field name). Always empty for errors produced by the gateway. */
    public record FieldErrorDetail(String field, String message) {
    }
}
