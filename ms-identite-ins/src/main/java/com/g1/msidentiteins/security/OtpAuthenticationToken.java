package com.g1.msidentiteins.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;

import java.util.List;

/** Unauthenticated login attempt: a CIN and the one-time password typed by the user. */
public class OtpAuthenticationToken extends AbstractAuthenticationToken {

    private final String cin;
    private transient String code;

    public OtpAuthenticationToken(String cin, String code) {
        super(List.of());
        this.cin = cin;
        this.code = code;
        setAuthenticated(false);
    }

    @Override
    public Object getPrincipal() {
        return cin;
    }

    @Override
    public Object getCredentials() {
        return code;
    }

    @Override
    public void eraseCredentials() {
        super.eraseCredentials();
        code = null;
    }
}
