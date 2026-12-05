package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;

import java.time.LocalDate;

/** A MEMBRE_COMITE_CERT account with its nomination and mandate. */
public record MembreComiteCertificationResponse(
        CompteResponse compte,
        @JsonProperty("matricule_agence") String matriculeAgence,
        String qualite,
        @JsonProperty("date_debut_mandat") LocalDate dateDebutMandat,
        @JsonProperty("date_fin_mandat") LocalDate dateFinMandat,
        @JsonProperty("statut_nomination") StatutAffectation statutNomination) {
}
