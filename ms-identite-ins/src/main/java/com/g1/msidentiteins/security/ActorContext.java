package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.Role;

/**
 * The authenticated caller, built from the platform JWT by {@link ActorJwtAuthenticationConverter}:
 * {@code role} = first known role of the {@code roles} claim (null for tokens without roles, e.g.
 * service tokens), {@code actorId} = {@code sub}, {@code actorIns} = {@code ins} claim.
 */
public record ActorContext(Role role, String actorId, String actorIns) {

    public boolean isReceptionniste() {
        return role == Role.RECEPTIONNISTE;
    }

    public boolean isPatient() {
        return role == Role.PATIENT;
    }

    public String displayName() {
        if (actorId != null && !actorId.isBlank()) {
            return actorId;
        }
        return role != null ? role.name() : "unknown";
    }
}
