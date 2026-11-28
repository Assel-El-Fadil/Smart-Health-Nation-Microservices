package com.g1.msidentiteins.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AccessTokenCustomizerTest {

    private final AccessTokenCustomizer customizer = new AccessTokenCustomizer("platform-api");

    @Test
    void accessTokenAudienceIsReplacedByPlatformAudience() {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder().subject("client").audience(List.of("client"));
        customizer.customize(context(OAuth2TokenType.ACCESS_TOKEN, claims));

        JwtClaimsSet built = claims.build();
        assertThat(built.getAudience()).containsExactly("platform-api");
        assertThat(built.getClaims()).doesNotContainKeys("roles", "authorities");
    }

    @Test
    void idTokenIsLeftUntouched() {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder().subject("user").audience(List.of("client"));
        customizer.customize(context(new OAuth2TokenType(OidcParameterNames.ID_TOKEN), claims));

        assertThat(claims.build().getAudience()).containsExactly("client");
    }

    private static JwtEncodingContext context(OAuth2TokenType type, JwtClaimsSet.Builder claims) {
        return JwtEncodingContext.with(JwsHeader.with(SignatureAlgorithm.RS256), claims)
                .tokenType(type)
                .build();
    }
}
