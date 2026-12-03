package com.g1.msidentiteins.web;

import org.springframework.http.HttpStatus;

/** 422: the request is well-formed but a business rule forbids the operation. */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String code, String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }
}
