package com.g1.msfacturationamo.web;

import com.g1.msfacturationamo.service.ExceptionCodes;
import com.g1.msfacturationamo.web.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MethodArgumentNotValidException;

/**
 * PII-free error mapping. Only the correlation id and the stable error code are logged;
 * exception messages and binding/rejected values are never logged or echoed.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String CORRELATION_MDC_KEY = "correlationId";

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException exception) {
        warn(exception.getCode());
        return ResponseEntity.status(exception.getStatus())
                .body(new ErrorResponse(exception.getCode(), exception.getMessage()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErrorResponse> handleInvalidRequest(Exception exception) {
        warn(ExceptionCodes.VALIDATION_ERROR);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(ExceptionCodes.VALIDATION_ERROR, "Requête invalide."));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException exception) {
        warn(ExceptionCodes.VALIDATION_ERROR);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(ExceptionCodes.VALIDATION_ERROR, "Paramètre requis manquant."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException exception) {
        warn(ExceptionCodes.CONFLIT_IDEMPOTENCE);
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(ExceptionCodes.CONFLIT_IDEMPOTENCE, "Rejeu avec un payload différent"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        warn(ExceptionCodes.ERREUR_INTERNE);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(ExceptionCodes.ERREUR_INTERNE, "Erreur interne."));
    }

    private static void warn(String code) {
        String correlationId = MDC.get(CORRELATION_MDC_KEY);
        log.warn("correlation_id={} code={}", correlationId == null ? "" : correlationId, code);
    }
}
