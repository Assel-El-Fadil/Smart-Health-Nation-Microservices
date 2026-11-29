package com.g1.msfacturationamo.security;

import com.g1.msfacturationamo.config.PlatformRoles;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns a validated JWT (signature, exp/nbf, iss, aud already checked by the decoder) into a
 * {@link JwtAuthenticationToken}: {@code SCOPE_*} authorities from the token scopes plus
 * {@code ROLE_<name>} for every known role in the {@code roles} claim.
 * <p>
 * Identity is taken ONLY from the JWT. Caller-supplied {@code X-Actor-*} headers are ignored.
 */
public class PlatformJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        List<PlatformRole> roles = PlatformRoles.parseAll(jwt.getClaimAsStringList(PlatformRoles.ROLES_CLAIM));

        List<GrantedAuthority> authorities = new ArrayList<>(scopes.convert(jwt));
        roles.forEach(role -> authorities.add(new SimpleGrantedAuthority(PlatformRoles.AUTHORITY_PREFIX + role.name())));

        return new JwtAuthenticationToken(jwt, authorities);
    }
}
