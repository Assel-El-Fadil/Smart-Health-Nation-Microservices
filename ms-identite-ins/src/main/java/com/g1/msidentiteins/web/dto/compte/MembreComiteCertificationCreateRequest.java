package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** {@code date_fin_mandat} must not precede {@code date_debut_mandat}; {@code statut_nomination} defaults to ACTIVE. */
public record MembreComiteCertificationCreateRequest(
        @Valid @NotNull CompteCreateRequest compte,
        @NotBlank @Size(max = 64) @JsonProperty("matricule_agence") String matriculeAgence,
        @NotBlank @Size(max = 120) String qualite,
        @NotNull @JsonProperty("date_debut_mandat") LocalDate dateDebutMandat,
        @JsonProperty("date_fin_mandat") LocalDate dateFinMandat,
        @JsonProperty("statut_nomination") StatutAffectation statutNomination) {
}
