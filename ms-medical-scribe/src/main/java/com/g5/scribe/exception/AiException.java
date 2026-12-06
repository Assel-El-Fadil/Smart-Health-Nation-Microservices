package com.g5.scribe.exception;
import org.springframework.http.HttpStatus;
public class AiException extends ScribeException {
 public final String code;
 public AiException(HttpStatus status,String code,String message){super(status,message);this.code=code;}
}