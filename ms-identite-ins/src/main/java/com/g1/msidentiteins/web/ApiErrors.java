package com.g1.msidentiteins.web;

import com.g1.msidentiteins.security.CorrelationIdFilter;
import com.g1.msidentiteins.web.dto.ErrorResponse;
import com.g1.msidentiteins.web.dto.ErrorResponse.FieldErrorDetail;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;

/**
 * Builds {@link ErrorResponse}s. Single place shared by the exception advice, the security
 * chain's 401/403 handlers and the {@code /error} fallback, so every error looks the same.
 */
public final class ApiErrors {

    private ApiErrors() {
    }

    public static ErrorResponse of(HttpStatus status, String code, String message, HttpServletRequest request) {
        return of(status, code, message, request, List.of());
    }

    public static ErrorResponse of(HttpStatus status, String code, String message, HttpServletRequest request,
                                   List<FieldErrorDetail> details) {
        return new ErrorResponse(
                status.value(),
                status.getReasonPhrase(),
                code,
                message,
                path(request),
                Instant.now(),
                correlationId(request),
                details == null ? List.of() : List.copyOf(details));
    }

    /** Original request path, also when called during an error dispatch. */
    static String path(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Object original = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        return original != null ? original.toString() : request.getRequestURI();
    }

    static String correlationId(HttpServletRequest request) {
        if (request != null && request.getAttribute(CorrelationIdFilter.ATTRIBUTE_NAME) instanceof String id) {
            return id;
        }
        return MDC.get(CorrelationIdFilter.MDC_KEY);
    }

    /** {@code matriculeAgence} -> {@code matricule_agence}, per path segment ({@code affectations[0].etablissementId}). */
    public static String toJsonFieldName(String javaPath) {
        if (javaPath == null) {
            return null;
        }
        StringBuilder out = new StringBuilder(javaPath.length() + 8);
        for (int i = 0; i < javaPath.length(); i++) {
            char c = javaPath.charAt(i);
            if (Character.isUpperCase(c)) {
                out.append('_').append(Character.toLowerCase(c));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
