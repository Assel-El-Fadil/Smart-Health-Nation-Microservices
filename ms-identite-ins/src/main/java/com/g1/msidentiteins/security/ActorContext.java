package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.ROLE;

public record ActorContext(ROLE role, String actorId, String actorIns) {

    public boolean isReceptionniste() {
        return role == ROLE.RECEPTIONNISTE;
    }

    public boolean isPatient() {
        return role == ROLE.PATIENT;
    }

    public String displayName() {
        if (actorId != null && !actorId.isBlank()) {
            return actorId;
        }
        return role.name();
    }
}
