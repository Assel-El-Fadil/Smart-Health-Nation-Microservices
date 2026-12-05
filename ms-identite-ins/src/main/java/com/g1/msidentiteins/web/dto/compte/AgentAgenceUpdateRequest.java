package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.UniteAgence;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update: null fields are left unchanged. */
public record AgentAgenceUpdateRequest(
        @Valid CompteUpdateRequest compte,
        @Size(max = 64) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") @JsonProperty("matricule_agence") String matriculeAgence,
        @JsonProperty("unite_affectation") UniteAgence uniteAffectation,
        @JsonProperty("statut_affectation") StatutAffectation statutAffectation) {
}
