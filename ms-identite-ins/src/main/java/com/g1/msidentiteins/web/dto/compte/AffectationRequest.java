package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Établissement affectation. {@code service_affectation}: required free text for MEDECIN, one of
 * DSI / RSSI / SOC_LOCAL for DECLARANT_HOPITAL, optional for RECEPTIONNISTE. {@code statut}
 * defaults to ACTIVE.
 */
public record AffectationRequest(
        @NotBlank @Size(max = 64) @JsonProperty("etablissement_id") String etablissementId,
        @Size(max = 120) @JsonProperty("service_affectation") String serviceAffectation,
        StatutAffectation statut) {
}
