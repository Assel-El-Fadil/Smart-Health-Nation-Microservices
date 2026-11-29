package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.Role;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Token claim contract for the platform's IAM roles, shared by the token issuer
 * ({@link AccessTokenCustomizer}) and the resource-server side ({@link ActorJwtAuthenticationConverter}).
 * <ul>
 *     <li>{@code roles}: JSON array of {@link Role} names, e.g. {@code ["RECEPTIONNISTE"]}</li>
 *     <li>{@code ins}: the INS of the acting patient (only for PATIENT users)</li>
 * </ul>
 * Spring authorities are {@code ROLE_<name>}.
 */
public final class PlatformRoles {

    public static final String ROLES_CLAIM = "roles";
    public static final String INS_CLAIM = "ins";
    public static final String AUTHORITY_PREFIX = "ROLE_";

    private PlatformRoles() {
    }

    /** Parses a role name (case-insensitive, optional {@code ROLE_} prefix); unknown names are ignored. */
    public static Optional<Role> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith(AUTHORITY_PREFIX)) {
            normalized = normalized.substring(AUTHORITY_PREFIX.length());
        }
        try {
            return Optional.of(Role.valueOf(normalized));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Known roles among the given names, in order, without duplicates. */
    public static List<Role> parseAll(Collection<String> rawNames) {
        Set<Role> roles = new LinkedHashSet<>();
        if (rawNames != null) {
            rawNames.forEach(name -> parse(name).ifPresent(roles::add));
        }
        return List.copyOf(roles);
    }
}
