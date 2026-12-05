package com.g1.msidentiteins.web;

import org.springframework.http.HttpStatus;

/** 403: the caller is authenticated but may not perform this operation on this resource. */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String code, String message) {
        super(HttpStatus.FORBIDDEN, code, message);
    }
}
