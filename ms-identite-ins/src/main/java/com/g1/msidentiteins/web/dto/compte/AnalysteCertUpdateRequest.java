package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.EquipeCert;
import com.g1.msidentiteins.entity.StatutAffectation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update: null fields are left unchanged. */
public record AnalysteCertUpdateRequest(
        @Valid CompteUpdateRequest compte,
        @Size(max = 64) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") @JsonProperty("matricule_cert") String matriculeCert,
        @JsonProperty("equipe_affectation") EquipeCert equipeAffectation,
        @JsonProperty("statut_affectation") StatutAffectation statutAffectation) {
}
