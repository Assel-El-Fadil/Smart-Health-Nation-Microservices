package com.g1.apigateway.web;

import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.web.reactive.error.DefaultErrorAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Errors raised while handling a request (no route for the path, no instance available for an
 * {@code lb://} route, upstream timeout, unexpected exception) are rendered by Spring Boot's error
 * handler; this makes its JSON body the platform's {@link ErrorResponse} format. Never exposes
 * exception messages or stack traces.
 */
@Component
public class GatewayErrorAttributes extends DefaultErrorAttributes {

    @Override
    public Map<String, Object> getErrorAttributes(ServerRequest request, ErrorAttributeOptions options) {
        Map<String, Object> defaults = super.getErrorAttributes(request, ErrorAttributeOptions.defaults());
        Object rawStatus = defaults.get("status");
        HttpStatusCode status = rawStatus instanceof Integer value
                ? HttpStatusCode.valueOf(value)
                : HttpStatus.INTERNAL_SERVER_ERROR;
        ErrorResponse error = GatewayErrors.forStatus(status, request.exchange());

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
}
