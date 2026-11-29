package com.g1.msidentiteins.web;

import org.springframework.http.HttpStatus;

/** 404: the resource does not exist (or must not be revealed to this caller). */
public class NotFoundException extends ApiException {

    public NotFoundException(String code, String message) {
        super(HttpStatus.NOT_FOUND, code, message);
    }
}
