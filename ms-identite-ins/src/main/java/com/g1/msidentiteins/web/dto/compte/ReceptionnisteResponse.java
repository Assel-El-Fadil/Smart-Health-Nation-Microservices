package com.g1.msidentiteins.web.dto.compte;

import java.util.List;

/** A RECEPTIONNISTE account with its affectations (at most one ACTIVE). */
public record ReceptionnisteResponse(
        CompteResponse compte,
        List<AffectationResponse> affectations) {
}
