package com.g1.apigateway.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ServerWebExchange;

import java.time.Instant;
import java.util.List;

/**
 * Codes and messages of the errors produced by the gateway itself, and the builder of their
 * {@link ErrorResponse}. Codes shared with ms-identite-ins keep the same names (UNAUTHENTICATED,
 * FORBIDDEN, RESOURCE_NOT_FOUND, …); messages are French, like the services'.
 */
public final class GatewayErrors {

    public static final String UNAUTHENTICATED = "UNAUTHENTICATED";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String RESOURCE_NOT_FOUND = "RESOURCE_NOT_FOUND";
    public static final String TOO_MANY_REQUESTS = "TOO_MANY_REQUESTS";
    public static final String SERVICE_UNAVAILABLE = "SERVICE_UNAVAILABLE";
    public static final String GATEWAY_TIMEOUT = "GATEWAY_TIMEOUT";
    public static final String BAD_GATEWAY = "BAD_GATEWAY";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    private GatewayErrors() {
    }

    public static ErrorResponse of(HttpStatusCode statusCode, String code, String message, ServerWebExchange exchange) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        return new ErrorResponse(
                statusCode.value(),
                status != null ? status.getReasonPhrase() : "HTTP " + statusCode.value(),
                code,
                message,
                exchange == null ? null : exchange.getRequest().getPath().value(),
                Instant.now(),
                exchange == null ? null : CorrelationIdWebFilter.correlationId(exchange),
                List.of());
    }

    /** Error for a status only (gateway-generated responses without a specific code). */
    public static ErrorResponse forStatus(HttpStatusCode statusCode, ServerWebExchange exchange) {
        return of(statusCode, codeFor(statusCode.value()), messageFor(statusCode.value()), exchange);
    }

    public static String codeFor(int status) {
        return switch (status) {
            case 400 -> "MALFORMED_REQUEST";
            case 401 -> UNAUTHENTICATED;
            case 403 -> FORBIDDEN;
            case 404 -> RESOURCE_NOT_FOUND;
            case 405 -> "METHOD_NOT_ALLOWED";
            case 406 -> "NOT_ACCEPTABLE";
            case 413 -> "PAYLOAD_TOO_LARGE";
            case 415 -> "UNSUPPORTED_MEDIA_TYPE";
            case 429 -> TOO_MANY_REQUESTS;
            case 502 -> BAD_GATEWAY;
            case 503 -> SERVICE_UNAVAILABLE;
            case 504 -> GATEWAY_TIMEOUT;
            default -> status >= 500 ? INTERNAL_ERROR : "HTTP_" + status;
        };
    }

    public static String messageFor(int status) {
        return switch (status) {
            case 400 -> "Requête invalide.";
            case 401 -> "Authentification requise (jeton Bearer valide).";
            case 403 -> "Accès refusé.";
            case 404 -> "Ressource introuvable.";
            case 405 -> "Méthode HTTP non autorisée pour cette ressource.";
            case 406 -> "Format de réponse demandé non disponible.";
            case 413 -> "Requête trop volumineuse.";
            case 415 -> "Type de contenu non pris en charge.";
            case 429 -> "Trop de requêtes. Réessayez dans quelques instants.";
            case 502 -> "Le service en amont est injoignable.";
            case 503 -> "Service temporairement indisponible. Réessayez plus tard.";
            case 504 -> "Le service n'a pas répondu à temps.";
            default -> status >= 500
                    ? "Une erreur interne est survenue. Réessayez plus tard ou contactez le support en indiquant le correlation_id."
                    : "La requête n'a pas pu être traitée.";
        };
    }
}
