package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;
import jakarta.validation.constraints.Size;

/** Partial update of an affectation (the établissement itself cannot change); null fields are left unchanged. */
public record AffectationUpdateRequest(
        @Size(max = 120) @JsonProperty("service_affectation") String serviceAffectation,
        StatutAffectation statut) {
}
