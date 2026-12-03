package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record MedecinResponse(
        CompteResponse compte,
        String inpe,
        @JsonProperty("numero_ordre") String numeroOrdre,
        String specialite,
        List<AffectationResponse> affectations) {
}
