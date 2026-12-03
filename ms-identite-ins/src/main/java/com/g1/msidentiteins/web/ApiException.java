package com.g1.msidentiteins.web;

import org.springframework.http.HttpStatus;

/**
 * An error with a known HTTP status and a stable {@code code}, rendered by
 * {@link GlobalExceptionHandler} in the uniform {@link com.g1.msidentiteins.web.dto.ErrorResponse}
 * format. Prefer the typed subclasses, whose status follows from the kind of error:
 * {@link BadRequestException} (400), {@link ForbiddenException} (403), {@link NotFoundException}
 * (404), {@link ConflictException} (409), {@link BusinessRuleException} (422).
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
