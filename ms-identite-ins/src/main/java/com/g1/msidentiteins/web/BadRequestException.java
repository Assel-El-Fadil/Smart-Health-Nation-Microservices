package com.g1.msidentiteins.web;

import org.springframework.http.HttpStatus;

/** 400: the request content is invalid (bad value, inconsistent fields). */
public class BadRequestException extends ApiException {

    public BadRequestException(String code, String message) {
        super(HttpStatus.BAD_REQUEST, code, message);
    }
}
