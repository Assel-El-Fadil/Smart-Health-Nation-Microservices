package com.g1.apigateway.web;

import com.g1.apigateway.config.FallbackProperties;
import com.g1.apigateway.resilience.OriginalPathRecordingFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Circuit-breaker fallback ({@code forward:/fallback/{service}}), for every HTTP method.
 * <p>
 * Always answers {@code 503 Service Unavailable} in the platform's uniform {@link ErrorResponse}
 * format (code {@code SERVICE_UNAVAILABLE}) with a {@code Retry-After} header; never a fake
 * success. {@code path} is the path the client originally requested. Exposes no internals (no
 * exception, stack trace or instance host). Reached internally through the gateway's forward
 * (which does not re-enter the security filter chain); a direct client call needs a valid JWT and
 * then gets the same 503.
 */
@RestController
class FallbackController {

    private static final Pattern SERVICE_NAME = Pattern.compile("[a-z0-9-]{1,64}");

    private final FallbackProperties properties;

    FallbackController(FallbackProperties properties) {
        this.properties = properties;
    }

    @RequestMapping("/fallback/{service}")
    Mono<ResponseEntity<ErrorResponse>> fallback(@PathVariable String service, ServerWebExchange exchange) {
        // Only echo well-formed service names (the path is client-controllable on direct calls).
        String serviceName = SERVICE_NAME.matcher(service).matches() ? service : "upstream service";
        String originalPath = exchange.getAttribute(OriginalPathRecordingFilter.ORIGINAL_PATH_ATTR);

        ErrorResponse error = new ErrorResponse(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase(),
                GatewayErrors.SERVICE_UNAVAILABLE,
                "Le service « " + serviceName + " » est temporairement indisponible. Réessayez plus tard.",
                originalPath != null ? originalPath : exchange.getRequest().getPath().value(),
                Instant.now(),
                CorrelationIdWebFilter.correlationId(exchange),
                List.of());

        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, properties.retryAfter().toSeconds())))
                .body(error));
    }
}
