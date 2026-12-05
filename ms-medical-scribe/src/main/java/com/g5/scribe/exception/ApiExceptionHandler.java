package com.g5.scribe.exception;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
@RestControllerAdvice
public class ApiExceptionHandler {
 @ExceptionHandler(ScribeException.class) ResponseEntity<ProblemDetail> scribe(ScribeException e){return problem(e.status,e.getMessage());}
 @ExceptionHandler({MethodArgumentNotValidException.class,org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,org.springframework.web.multipart.support.MissingServletRequestPartException.class}) ResponseEntity<ProblemDetail> validation(){return problem(HttpStatus.BAD_REQUEST,"Champs invalides, absents ou confirmation manquante");}
 @ExceptionHandler(MaxUploadSizeExceededException.class) ResponseEntity<ProblemDetail> size(){return problem(HttpStatus.PAYLOAD_TOO_LARGE,"Audio limite a 20 Mo");}
 @ExceptionHandler(ConcurrencyFailureException.class) ResponseEntity<ProblemDetail> conflict(){return problem(HttpStatus.CONFLICT,"Modification concurrente : rechargez la session");}
 @ExceptionHandler(DataAccessException.class) ResponseEntity<ProblemDetail> database(){return problem(HttpStatus.SERVICE_UNAVAILABLE,"Base temporairement indisponible. Rechargez la session avant de reessayer.");}
 @ExceptionHandler(AccessDeniedException.class) ResponseEntity<ProblemDetail> forbidden(){return problem(HttpStatus.FORBIDDEN,"Acces reserve au medecin autorise");}
 @ExceptionHandler(Exception.class) ResponseEntity<ProblemDetail> other(){return problem(HttpStatus.INTERNAL_SERVER_ERROR,"Traitement impossible. Aucune confirmation de sauvegarde ou de publication.");}
 private ResponseEntity<ProblemDetail> problem(HttpStatus status,String detail){return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status,detail));}
}