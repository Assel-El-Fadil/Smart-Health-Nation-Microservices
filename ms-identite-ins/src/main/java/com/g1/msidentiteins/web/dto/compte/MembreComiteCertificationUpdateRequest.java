package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Partial update: null fields are left unchanged. Ending a mandate: see {@link FinMandatRequest}. */
public record MembreComiteCertificationUpdateRequest(
        @Valid CompteUpdateRequest compte,
        @Size(max = 64) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") @JsonProperty("matricule_agence") String matriculeAgence,
        @Size(max = 120) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String qualite,
        @JsonProperty("date_debut_mandat") LocalDate dateDebutMandat,
        @JsonProperty("date_fin_mandat") LocalDate dateFinMandat,
        @JsonProperty("statut_nomination") StatutAffectation statutNomination) {
}
