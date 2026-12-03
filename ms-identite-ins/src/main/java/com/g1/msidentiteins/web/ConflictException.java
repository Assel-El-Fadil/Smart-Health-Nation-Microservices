package com.g1.msidentiteins.web;

import org.springframework.http.HttpStatus;

/** 409: the request conflicts with the current state (duplicate value, state already reached). */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
