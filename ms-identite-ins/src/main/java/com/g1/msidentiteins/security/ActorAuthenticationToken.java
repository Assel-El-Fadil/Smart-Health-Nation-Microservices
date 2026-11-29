package com.g1.msidentiteins.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

import java.util.Collection;
import java.util.Map;

/**
 * Authentication for a validated platform JWT whose principal is the {@link ActorContext}
 * (role, subject, INS), so controllers can keep using {@code @AuthenticationPrincipal ActorContext}.
 * The raw token stays available through {@link #getToken()}.
 */
public class ActorAuthenticationToken extends AbstractOAuth2TokenAuthenticationToken<Jwt> {

    public ActorAuthenticationToken(Jwt jwt, ActorContext actor, Collection<? extends GrantedAuthority> authorities) {
        super(jwt, actor, jwt, authorities);
        setAuthenticated(true);
    }

    public ActorContext getActor() {
        return (ActorContext) getPrincipal();
    }

    @Override
    public String getName() {
        return getToken().getSubject();
    }

    @Override
    public Map<String, Object> getTokenAttributes() {
        return getToken().getClaims();
    }
}
