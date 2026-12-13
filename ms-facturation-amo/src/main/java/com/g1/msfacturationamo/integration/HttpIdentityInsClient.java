package com.g1.msfacturationamo.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.config.CorrelationIdFilter;
import com.g1.msfacturationamo.web.ApiException;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.TimeoutException;

/**
 * GET {baseUrl}/api/v1/ins/{ins} with the caller's Bearer token and the canonical correlation id.
 * Neither the INS nor the upstream body is ever logged or echoed in an error message.
 */
@Component
public class HttpIdentityInsClient implements IdentityInsClient {

    private static final String CORRELATION_MDC_KEY = "correlationId";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    public HttpIdentityInsClient(
            @Qualifier("identityRestClient") RestClient restClient,
            ObjectMapper objectMapper,
            @Value("${identity.service.base-url}") String baseUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl;
    }

    @Override
    public InsEligibility verify(String ins) {
        return verify(ins, bearerToken());
    }

    public InsEligibility verify(String ins, String bearerToken) {
        String body;
        try {
            body = fetch(ins, bearerToken);
            if (body == null || body.isBlank()) {
                throw unavailable();
            }
            return objectMapper.readValue(body, InsEligibility.class);
        } catch (ResourceAccessException e) {
            throw hasTimeoutCause(e) ? timeout() : unavailable();
        } catch (IOException e) {
            throw hasTimeoutCause(e) ? timeout() : unavailable();
        } catch (IllegalArgumentException e) {
            throw unavailable();
        }
    }

    private String fetch(String ins, String bearerToken) {
        RestClient.RequestHeadersSpec<?> request = restClient.get()
                .uri(baseUrl + "/api/v1/ins/{ins}", ins)
                .header(CorrelationIdFilter.HEADER_NAME, correlationIdOrEmpty());
        if (bearerToken != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
        }
        return request.retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw upstreamError(res.getStatusCode());
                })
                .body(String.class);
    }

    private static ApiException upstreamError(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> new ApiException(HttpStatus.BAD_REQUEST, "INS_INVALIDE", "INS invalide");
            case 401 -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentification requise.");
            case 403 -> new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Accès interdit.");
            case 404 -> new ApiException(HttpStatus.NOT_FOUND, "INS_INCONNU", "Identité inconnue");
            case 504 -> timeout();
            default -> unavailable();
        };
    }

    private static String bearerToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            return jwtAuthentication.getToken().getTokenValue();
        }
        return null;
    }

    private static String correlationIdOrEmpty() {
        String correlationId = MDC.get(CORRELATION_MDC_KEY);
        return correlationId == null ? "" : correlationId;
    }

    private static boolean hasTimeoutCause(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof TimeoutException || current instanceof HttpTimeoutException
                    || current instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }

    private static ApiException timeout() {
        return new ApiException(HttpStatus.GATEWAY_TIMEOUT, "INS_SERVICE_TIMEOUT",
                "Service identité indisponible (délai dépassé).");
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "INS_SERVICE_INDISPONIBLE",
                "Service identité indisponible.");
    }
}
