package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** A DECLARANT_HOPITAL account with its affectations. */
public record DeclarantHopitalResponse(
        CompteResponse compte,
        @JsonProperty("matricule_professionnel") String matriculeProfessionnel,
        List<AffectationResponse> affectations) {
}
