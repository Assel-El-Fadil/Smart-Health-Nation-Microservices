package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.Role;

import java.util.List;

/**
 * The authenticated caller, built from the platform JWT by {@link ActorJwtAuthenticationConverter}:
 * {@code roles} = the known roles of the {@code roles} claim (a person may hold several; empty for
 * service tokens), {@code actorId} = {@code sub}, {@code actorIns} = {@code ins} claim.
 */
public record ActorContext(List<Role> roles, String actorId, String actorIns) {

    public ActorContext {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }

    public boolean hasAnyRole(Role... candidates) {
        for (Role candidate : candidates) {
            if (roles.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    public boolean isReceptionniste() {
        return hasRole(Role.RECEPTIONNISTE);
    }

    /** A patient acting for themselves only (no professional role on the same token). */
    public boolean isPatient() {
        return roles.equals(List.of(Role.PATIENT));
    }

    public String displayName() {
        if (actorId != null && !actorId.isBlank()) {
            return actorId;
        }
        return roles.isEmpty() ? "unknown" : roles.get(0).name();
    }
}
