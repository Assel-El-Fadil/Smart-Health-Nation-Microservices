package com.g1.msfacturationamo.config;

import com.g1.msfacturationamo.security.PlatformRole;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Token claim contract for the platform's IAM roles, shared by the token issuer
 * (ms-identite-ins) and this resource server.
 * <ul>
 *     <li>{@code roles}: JSON array of {@link PlatformRole} names, e.g. {@code ["PHARMACIEN"]}</li>
 *     <li>Spring authorities are {@code ROLE_<name>}.</li>
 * </ul>
 * Caller-supplied identity headers ({@code X-Actor-*}) are never part of this contract.
 */
public final class PlatformRoles {

    public static final String ROLES_CLAIM = "roles";
    public static final String AUTHORITY_PREFIX = "ROLE_";

    private PlatformRoles() {
    }

    /** Parses a role name (case-insensitive, optional {@code ROLE_} prefix); unknown names are ignored. */
    public static Optional<PlatformRole> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith(AUTHORITY_PREFIX)) {
            normalized = normalized.substring(AUTHORITY_PREFIX.length());
        }
        try {
            return Optional.of(PlatformRole.valueOf(normalized));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Known roles among the given names, in order, without duplicates. */
    public static List<PlatformRole> parseAll(Collection<String> rawNames) {
        Set<PlatformRole> roles = new LinkedHashSet<>();
        if (rawNames != null) {
            rawNames.forEach(name -> parse(name).ifPresent(roles::add));
        }
        return List.copyOf(roles);
    }
}
