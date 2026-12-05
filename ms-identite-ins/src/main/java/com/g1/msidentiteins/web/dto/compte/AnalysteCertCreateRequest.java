package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.EquipeCert;
import com.g1.msidentiteins.entity.StatutAffectation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code statut_affectation} defaults to ACTIVE. */
public record AnalysteCertCreateRequest(
        @Valid @NotNull CompteCreateRequest compte,
        @NotBlank @Size(max = 64) @JsonProperty("matricule_cert") String matriculeCert,
        @NotNull @JsonProperty("equipe_affectation") EquipeCert equipeAffectation,
        @JsonProperty("statut_affectation") StatutAffectation statutAffectation) {
}
