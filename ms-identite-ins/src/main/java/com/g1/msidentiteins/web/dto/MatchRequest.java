package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Input of POST /api/v1/ins/match. Deliberately permissive: the service owns the
 * "at least one criterion" rule and returns VALIDATION_ERROR when it is not met.
 */
public record MatchRequest(
        @Size(max = 64) String ins,
        @Size(max = 16) String cnie,
        @Size(max = 80) String nom,
        @Size(max = 80) String prenom,
        @JsonProperty("date_naissance") LocalDate dateNaissance,
        @Pattern(regexp = "^[A-Za-z]{0,16}$") String sexe,
        @Valid @JsonProperty("local_identifier") LocalIppRef localIdentifier) {

    public record LocalIppRef(
            @JsonProperty("establishment_code") @Size(max = 64) String establishmentCode,
            @Size(max = 64) String ipp) {
    }
}
