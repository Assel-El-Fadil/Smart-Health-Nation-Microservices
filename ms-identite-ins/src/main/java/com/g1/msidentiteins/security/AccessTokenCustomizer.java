package com.g1.msidentiteins.security;

import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

import java.util.List;

/**
 * Customizes JWT access tokens before they are signed.
 */
public class AccessTokenCustomizer implements OAuth2TokenCustomizer<JwtEncodingContext> {

    private final String audience;

    public AccessTokenCustomizer(String audience) {
        this.audience = audience;
    }

    @Override
    public void customize(JwtEncodingContext context) {
        if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
            return;
        }
        // All platform APIs (gateway and business services) validate this audience.
        context.getClaims().audience(List.of(audience));

        // TODO(account-domain): EXTENSION POINT for custom claims.
        //  Once users/roles/permissions exist, add e.g. "roles"/"authorities" here, derived from
        //  context.getPrincipal() (user logins) - not for client_credentials tokens, whose subject
        //  is the client itself. Keep tokens small; do not put personal data in them.
    }
}
