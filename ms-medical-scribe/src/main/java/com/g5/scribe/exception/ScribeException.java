package com.g5.scribe.exception;
import org.springframework.http.HttpStatus;
public class ScribeException extends RuntimeException {
 public final HttpStatus status;
 public ScribeException(HttpStatus status,String message) {super(message);this.status=status;}
}