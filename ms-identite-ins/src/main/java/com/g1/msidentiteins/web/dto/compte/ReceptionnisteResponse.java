package com.g1.msidentiteins.web.dto.compte;

import java.util.List;

public record ReceptionnisteResponse(
        CompteResponse compte,
        List<AffectationResponse> affectations) {
}
