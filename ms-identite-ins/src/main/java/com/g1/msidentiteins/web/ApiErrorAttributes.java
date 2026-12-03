package com.g1.msidentiteins.web;

import com.g1.msidentiteins.web.dto.ErrorResponse;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.web.servlet.error.DefaultErrorAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Errors that never reach the MVC exception advice (e.g. an exception thrown by a servlet filter)
 * are rendered by Spring Boot's {@code /error} endpoint; this makes its JSON body use the same
 * keys as {@link ErrorResponse}. Never exposes exception messages or stack traces.
 */
@Component
public class ApiErrorAttributes extends DefaultErrorAttributes {

    @Override
    public Map<String, Object> getErrorAttributes(WebRequest webRequest, ErrorAttributeOptions options) {
        HttpStatus status = status(webRequest);
        HttpServletRequest request = webRequest instanceof ServletWebRequest servlet ? servlet.getRequest() : null;
        String message = status.is5xxServerError() ? GlobalExceptionHandler.INTERNAL_MESSAGE : status.getReasonPhrase();
        ErrorResponse error = ApiErrors.of(status, ErrorCodes.forStatus(status.value()), message, request);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", error.status());
        body.put("error", error.error());
        body.put("code", error.code());
        body.put("message", error.message());
        body.put("path", error.path());
        body.put("timestamp", error.timestamp());
        body.put("correlation_id", error.correlationId());
        body.put("details", error.details());
        return body;
    }

    private static HttpStatus status(WebRequest request) {
        Object code = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE, RequestAttributes.SCOPE_REQUEST);
        if (code instanceof Integer value) {
            HttpStatus status = HttpStatus.resolve(value);
            if (status != null) {
                return status;
            }
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
