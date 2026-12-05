package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Affectations: any number; {@code service_affectation} must be DSI, RSSI or SOC_LOCAL. */
public record DeclarantHopitalCreateRequest(
        @Valid @NotNull CompteCreateRequest compte,
        @NotBlank @Size(max = 64) @JsonProperty("matricule_professionnel") String matriculeProfessionnel,
        List<@Valid @NotNull AffectationRequest> affectations) {
}
