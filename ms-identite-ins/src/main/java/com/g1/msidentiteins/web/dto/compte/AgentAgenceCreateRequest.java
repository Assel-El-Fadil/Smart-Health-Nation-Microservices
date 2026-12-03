package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.UniteAgence;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code statut_affectation} defaults to ACTIVE. */
public record AgentAgenceCreateRequest(
        @Valid @NotNull CompteCreateRequest compte,
        @NotBlank @Size(max = 64) @JsonProperty("matricule_agence") String matriculeAgence,
        @NotNull @JsonProperty("unite_affectation") UniteAgence uniteAffectation,
        @JsonProperty("statut_affectation") StatutAffectation statutAffectation) {
}
