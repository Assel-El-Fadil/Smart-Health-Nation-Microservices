package com.g1.msidentiteins.web;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.g1.msidentiteins.web.dto.ErrorResponse;
import com.g1.msidentiteins.web.dto.ErrorResponse.FieldErrorDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Turns every exception reaching the web layer into the uniform {@link ErrorResponse}.
 * <ul>
 *     <li>{@link ApiException} and its typed subclasses: their own status and code (business errors);</li>
 *     <li>Spring MVC exceptions (via {@link ResponseEntityExceptionHandler}): 400 / 404 / 405 / 406 /
 *     413 / 415 / 503 with a technical code from {@link ErrorCodes};</li>
 *     <li>security exceptions raised in controllers (method security): 401 / 403;</li>
 *     <li>anything unexpected: 500 {@code INTERNAL_ERROR}, logged with the correlation id, never
 *     exposing internal details to the client.</li>
 * </ul>
 * Errors raised by the security filters (missing/invalid token) are rendered with the same format
 * by {@code ResourceServerConfig}; errors outside MVC by {@link ApiErrorAttributes}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    static final String VALIDATION_MESSAGE = "La requête contient des champs invalides.";
    static final String INTERNAL_MESSAGE = "Une erreur interne est survenue. Réessayez plus tard ou contactez le support "
            + "en indiquant le correlation_id.";

    // ------------------------------------------------------------------ business errors

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex, HttpServletRequest request) {
        if (ex.getStatus().is5xxServerError()) {
            log.error("Server error {} on {}", ex.getCode(), request.getRequestURI(), ex);
        } else {
            log.debug("Business error {} ({}) on {}", ex.getCode(), ex.getStatus().value(), request.getRequestURI());
        }
        return respond(ex.getStatus(), ex.getCode(), ex.getMessage(), request, List.of(), null);
    }

    // ------------------------------------------------------------------ security (inside controllers)

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return respond(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Accès refusé.", request, List.of(), null);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return respond(HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHENTICATED,
                "Authentification requise (jeton Bearer valide).", request, List.of(), null);
    }

    // ------------------------------------------------------------------ data / query problems

    /** Unique constraint hit by a concurrent request (services check first; this is the safety net). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Data integrity violation on {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return respond(HttpStatus.CONFLICT, ErrorCodes.DATA_CONFLICT,
                "La requête entre en conflit avec des données existantes.", request, List.of(), null);
    }

    /** Unknown property in a {@code sort} parameter. */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ErrorResponse> handleUnknownSortProperty(PropertyReferenceException ex, HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, ErrorCodes.INVALID_SORT,
                "Propriété de tri inconnue : " + ex.getPropertyName(), request, List.of(), null);
    }

    /** Bean Validation on method parameters outside {@code @RequestBody}. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
        List<FieldErrorDetail> details = ex.getConstraintViolations().stream()
                .map(v -> new FieldErrorDetail(ApiErrors.toJsonFieldName(lastNode(v.getPropertyPath().toString())), v.getMessage()))
                .toList();
        return respond(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_ERROR, VALIDATION_MESSAGE, request, details, null);
    }

    // ------------------------------------------------------------------ anything else

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL_ERROR, INTERNAL_MESSAGE, request, List.of(), null);
    }

    // ------------------------------------------------------------------ Spring MVC exceptions

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        List<FieldErrorDetail> details = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> new FieldErrorDetail(ApiErrors.toJsonFieldName(err.getField()), err.getDefaultMessage()))
                .toList();
        List<FieldErrorDetail> global = ex.getBindingResult().getGlobalErrors().stream()
                .map(err -> new FieldErrorDetail(err.getObjectName(), err.getDefaultMessage()))
                .toList();
        return body(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_ERROR, VALIDATION_MESSAGE, request,
                concat(details, global), headers);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
                                                                            HttpHeaders headers, HttpStatusCode status,
                                                                            WebRequest request) {
        List<FieldErrorDetail> details = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream().map(error -> new FieldErrorDetail(
                        ApiErrors.toJsonFieldName(result.getMethodParameter().getParameterName()),
                        error.getDefaultMessage())))
                .toList();
        return body(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_ERROR, VALIDATION_MESSAGE, request, details, headers);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        List<FieldErrorDetail> details = List.of();
        if (ex.getCause() instanceof MismatchedInputException mismatch && !mismatch.getPath().isEmpty()) {
            String field = mismatch.getPath().stream()
                    .map(ref -> ref.getFieldName() != null ? ref.getFieldName() : "[" + ref.getIndex() + "]")
                    .collect(Collectors.joining(".")).replace(".[", "[");
            String message = "type de valeur invalide";
            if (mismatch instanceof InvalidFormatException invalid && invalid.getTargetType() != null
                    && invalid.getTargetType().isEnum()) {
                message = "valeur « " + invalid.getValue() + " » invalide ; valeurs possibles : "
                        + Arrays.toString(invalid.getTargetType().getEnumConstants());
            }
            details = List.of(new FieldErrorDetail(field, message));
        }
        return body(HttpStatus.BAD_REQUEST, ErrorCodes.MALFORMED_REQUEST, "Corps JSON invalide.", request, details, headers);
    }

    /** Every other Spring MVC exception ends here (see ResponseEntityExceptionHandler). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String code = ErrorCodes.forStatus(status.value());
        String message = status.getReasonPhrase();

        if (ex instanceof MissingServletRequestParameterException missing) {
            code = ErrorCodes.MISSING_PARAMETER;
            message = "Paramètre requis manquant : " + missing.getParameterName();
        } else if (ex instanceof MissingPathVariableException missing) {
            code = ErrorCodes.MISSING_PARAMETER;
            message = "Paramètre de chemin manquant : " + missing.getVariableName();
        } else if (ex instanceof ServletRequestBindingException) {
            code = ErrorCodes.MISSING_PARAMETER;
            message = "Paramètre ou en-tête requis manquant.";
        } else if (ex instanceof TypeMismatchException mismatch) {
            code = ErrorCodes.INVALID_PARAMETER;
            message = "Paramètre invalide : " + mismatch.getPropertyName();
        } else if (ex instanceof NoResourceFoundException) {
            message = "Ressource introuvable.";
        } else if (ex instanceof HttpRequestMethodNotSupportedException unsupported) {
            message = "Méthode HTTP non autorisée pour cette ressource : " + unsupported.getMethod() + ".";
        } else if (ex instanceof HttpMediaTypeNotSupportedException unsupported) {
            message = "Type de contenu non pris en charge : " + unsupported.getContentType()
                    + ". Utilisez application/json.";
        } else if (ex instanceof HttpMediaTypeNotAcceptableException) {
            message = "Format de réponse demandé non disponible (application/json uniquement).";
        } else if (ex instanceof MaxUploadSizeExceededException) {
            message = "Requête trop volumineuse.";
        } else if (ex instanceof AsyncRequestTimeoutException) {
            message = "Service temporairement indisponible. Réessayez plus tard.";
        } else if (ex instanceof ErrorResponseException errorResponse && status.is4xxClientError()
                && errorResponse.getBody().getDetail() != null) {
            message = errorResponse.getBody().getDetail();
        }

        if (status.is5xxServerError()) {
            log.error("Server error {} on {}", status.value(), servletRequest(request).getRequestURI(), ex);
            message = status == HttpStatus.SERVICE_UNAVAILABLE ? message : INTERNAL_MESSAGE;
        }
        return body(status, code, message, request, List.of(), headers);
    }

    // ------------------------------------------------------------------ helpers

    private ResponseEntity<Object> body(HttpStatus status, String code, String message, WebRequest request,
                                        List<FieldErrorDetail> details, HttpHeaders headers) {
        ErrorResponse error = ApiErrors.of(status, code, message, servletRequest(request), details);
        return ResponseEntity.status(status).headers(headers).body(error);
    }

    private static ResponseEntity<ErrorResponse> respond(HttpStatus status, String code, String message,
                                                         HttpServletRequest request, List<FieldErrorDetail> details,
                                                         HttpHeaders headers) {
        return ResponseEntity.status(status).headers(headers).body(ApiErrors.of(status, code, message, request, details));
    }

    private static HttpServletRequest servletRequest(WebRequest request) {
        return request instanceof ServletWebRequest servlet ? servlet.getRequest() : null;
    }

    private static String lastNode(String propertyPath) {
        int dot = propertyPath.lastIndexOf('.');
        return dot >= 0 ? propertyPath.substring(dot + 1) : propertyPath;
    }

    private static List<FieldErrorDetail> concat(List<FieldErrorDetail> a, List<FieldErrorDetail> b) {
        if (b.isEmpty()) {
            return a;
        }
        return java.util.stream.Stream.concat(a.stream(), b.stream()).toList();
    }
}
