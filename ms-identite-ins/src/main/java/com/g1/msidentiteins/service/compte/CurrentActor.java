package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.security.ActorContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Who is performing the current request, for the {@code created_by} / {@code updated_by} audit fields. */
@Component
public class CurrentActor {

    static final String SYSTEM = "system";

    public String id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return SYSTEM;
        }
        if (authentication.getPrincipal() instanceof ActorContext actor && actor.actorId() != null) {
            return actor.actorId();
        }
        String name = authentication.getName();
        return name != null && !name.isBlank() ? name : SYSTEM;
    }
}
