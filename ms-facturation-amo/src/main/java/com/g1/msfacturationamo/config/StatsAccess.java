package com.g1.msfacturationamo.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Stream;

final class StatsAccess {

    private static final Set<String> SCOPES = Set.of("stats.read", "SCOPE_stats.read");
    private static final Set<String> ROLES = Set.of("SUPER_ADMIN", "ROLE_SUPER_ADMIN", "SUPERVISION", "ROLE_SUPERVISION");

    private StatsAccess() {
    }

    static boolean allows(Authentication authentication) {
        if (!(authentication instanceof AbstractOAuth2TokenAuthenticationToken<?> bearer)
                || !(bearer.getToken() instanceof Jwt jwt) || !authentication.isAuthenticated()) {
            return false;
        }
        return scopes(jwt.getClaims().get("scope")).anyMatch(SCOPES::contains)
                || scopes(jwt.getClaims().get("scp")).anyMatch(SCOPES::contains)
                || roleClaims(jwt.getClaims().get("roles")).anyMatch(ROLES::contains);
    }

    private static Stream<String> scopes(Object claim) {
        return claim instanceof String value ? Arrays.stream(value.split("\\s+")) : roleClaims(claim);
    }

    private static Stream<String> roleClaims(Object claim) {
        return claim instanceof Collection<?> values
                ? values.stream().filter(String.class::isInstance).map(String.class::cast)
                : Stream.empty();
    }
}
