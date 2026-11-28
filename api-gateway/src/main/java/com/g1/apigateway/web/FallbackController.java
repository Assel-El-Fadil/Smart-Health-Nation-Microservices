package com.g1.apigateway.web;

import com.g1.apigateway.config.FallbackProperties;
import com.g1.apigateway.resilience.OriginalPathRecordingFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.regex.Pattern;

/**
 * Circuit-breaker fallback ({@code forward:/fallback/{service}}), for every HTTP method.
 * <p>
 * Always answers {@code 503 Service Unavailable} with an RFC 7807 problem and a {@code Retry-After}
 * header; never a fake success. Exposes no internals (no exception, stack trace or instance host).
 * Reached internally through the gateway's forward (which does not re-enter the security filter
 * chain); a direct client call needs a valid JWT and then gets the same 503.
 */
@RestController
class FallbackController {

    static final URI PROBLEM_TYPE = URI.create("urn:smart-health-nation:problem:service-unavailable");
    private static final Pattern SERVICE_NAME = Pattern.compile("[a-z0-9-]{1,64}");

    private final FallbackProperties properties;

    FallbackController(FallbackProperties properties) {
        this.properties = properties;
    }

    @RequestMapping("/fallback/{service}")
    Mono<ResponseEntity<ProblemDetail>> fallback(@PathVariable String service, ServerWebExchange exchange) {
        // Only echo well-formed service names (the path is client-controllable on direct calls).
        String serviceName = SERVICE_NAME.matcher(service).matches() ? service : "upstream service";

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The service '" + serviceName + "' is temporarily unavailable. Please retry later.");
        problem.setType(PROBLEM_TYPE);
        problem.setTitle("Service Unavailable");
        // Original client path when forwarded by the breaker; for a direct call Spring fills in the
        // request's own path (/fallback/...), which tells the caller nothing new.
        String originalPath = exchange.getAttribute(OriginalPathRecordingFilter.ORIGINAL_PATH_ATTR);
        if (originalPath != null) {
            problem.setInstance(URI.create(originalPath));
        }

        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, properties.retryAfter().toSeconds())))
                .body(problem));
    }
}
