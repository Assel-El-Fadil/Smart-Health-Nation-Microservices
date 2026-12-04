package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.DgsnVerificationStatus;

import java.time.LocalDate;

/** Result of a CNIE check against the simulated DGSN register ({@code GET /api/v1/ins/mock-dgsn/verify}). */
public record DgsnVerifyResponse(
        String cnie,
        DgsnVerificationStatus status,
        String nom,
        String prenom,
        @JsonProperty("date_naissance") LocalDate dateNaissance,
        String sexe,
        String message) {
}
