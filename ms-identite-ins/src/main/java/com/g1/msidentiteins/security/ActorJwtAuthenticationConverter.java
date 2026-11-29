package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.Role;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns a validated JWT (signature, exp/nbf, iss, aud already checked by the decoder) into an
 * {@link ActorAuthenticationToken}:
 * <ul>
 *     <li>authorities: {@code ROLE_<name>} for every known role in the {@code roles} claim, plus the
 *     usual {@code SCOPE_*} authorities;</li>
 *     <li>principal: {@link ActorContext}(first role or {@code null}, {@code sub}, {@code ins} claim).</li>
 * </ul>
 * Tokens without roles (e.g. {@code client_credentials} service tokens) are authenticated but hold
 * no role; role-protected endpoints answer 403 for them.
 */
public class ActorJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        List<Role> roles = PlatformRoles.parseAll(jwt.getClaimAsStringList(PlatformRoles.ROLES_CLAIM));

        List<GrantedAuthority> authorities = new ArrayList<>(scopes.convert(jwt));
        roles.forEach(role -> authorities.add(new SimpleGrantedAuthority(PlatformRoles.AUTHORITY_PREFIX + role.name())));

        ActorContext actor = new ActorContext(
                roles.isEmpty() ? null : roles.get(0),
                jwt.getSubject(),
                jwt.getClaimAsString(PlatformRoles.INS_CLAIM));
        return new ActorAuthenticationToken(jwt, actor, authorities);
    }
}
