package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;

/** An établissement affectation of an account for one role. */
public record AffectationResponse(
        Long id,
        @JsonProperty("etablissement_id") String etablissementId,
        @JsonProperty("service_affectation") String serviceAffectation,
        StatutAffectation statut) {
}
