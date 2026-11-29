package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;

public record AffectationResponse(
        Long id,
        @JsonProperty("etablissement_id") String etablissementId,
        @JsonProperty("service_affectation") String serviceAffectation,
        StatutAffectation statut) {
}
