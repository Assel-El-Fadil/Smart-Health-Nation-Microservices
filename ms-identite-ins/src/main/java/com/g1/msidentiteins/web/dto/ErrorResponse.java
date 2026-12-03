package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

/**
 * The single error format of this service, used for every error response under {@code /api/**}
 * (business errors, validation, security 401/403, unknown paths, unexpected failures). All keys
 * are always present so a frontend can read them without checks:
 * <pre>
 * {
 *   "status": 409,
 *   "error": "Conflict",
 *   "code": "EMAIL_DEJA_UTILISE",
 *   "message": "Cette adresse e-mail est déjà utilisée.",
 *   "path": "/api/v1/ins/comptes/medecins",
 *   "timestamp": "2026-11-29T21:40:00Z",
 *   "correlation_id": "6f1c…",
 *   "details": []
 * }
 * </pre>
 * {@code code} is stable and meant for program logic; {@code message} is human-readable (French);
 * {@code details} lists field errors (validation) and is empty otherwise. Success responses are
 * not wrapped. OAuth2 endpoints ({@code /oauth2/*}) keep the standard OAuth2 error format.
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

    /** One invalid field; {@code field} uses the JSON names of the request (e.g. {@code compte.email}). */
    public record FieldErrorDetail(String field, String message) {
    }
}
