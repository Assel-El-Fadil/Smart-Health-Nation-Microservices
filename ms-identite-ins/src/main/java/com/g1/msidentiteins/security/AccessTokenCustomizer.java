package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.ROLE;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

import java.util.List;

/**
 * Customizes JWT access tokens before they are signed.
 * <ul>
 *     <li>{@code aud} = the platform audience (validated by the gateway and every service);</li>
 *     <li>{@code roles} = the user's platform roles (see {@link PlatformRoles}), taken from the
 *     authenticated user's {@code ROLE_*} authorities. Not added for {@code client_credentials}
 *     tokens, whose subject is a client, not a person.</li>
 * </ul>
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

        if (!AuthorizationGrantType.CLIENT_CREDENTIALS.equals(context.getAuthorizationGrantType())) {
            List<String> roles = userRoles(context.getPrincipal());
            if (!roles.isEmpty()) {
                context.getClaims().claim(PlatformRoles.ROLES_CLAIM, roles);
            }
        }

        // TODO(account-domain): EXTENSION POINT for further claims.
        //  - "ins": the INS of a PATIENT user (PlatformRoles.INS_CLAIM), read from the account once it
        //    exists; LOT 3's consent endpoints use it to let patients act only on their own record.
        //  Keep tokens small; do not put other personal data in them.
    }

    private static List<String> userRoles(Authentication principal) {
        if (principal == null) {
            return List.of();
        }
        return PlatformRoles.parseAll(principal.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .filter(authority -> authority.startsWith(PlatformRoles.AUTHORITY_PREFIX))
                        .toList())
                .stream()
                .map(ROLE::name)
                .toList();
    }
}
